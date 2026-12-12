package com.paypulse.api.service;

import com.paypulse.api.domain.*;
import com.paypulse.api.exception.ApiExceptions.*;
import com.paypulse.api.repo.AccountRepository;
import com.paypulse.api.repo.LedgerEntryRepository;
import com.paypulse.api.repo.PaymentTransactionRepository;
import com.paypulse.api.web.dto.CreatePaymentRequest;
import com.paypulse.api.web.dto.PaymentResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentTransactionRepository txns;
    private final AccountRepository accounts;
    private final LedgerEntryRepository ledger;
    private final OutboxService outbox;
    private final IdempotencyService idempotency;
    private final TransactionTemplate tx;

    public PaymentService(PaymentTransactionRepository txns, AccountRepository accounts, LedgerEntryRepository ledger,
                          OutboxService outbox, IdempotencyService idempotency, PlatformTransactionManager tm) {
        this.txns = txns;
        this.accounts = accounts;
        this.ledger = ledger;
        this.outbox = outbox;
        this.idempotency = idempotency;
        this.tx = new TransactionTemplate(tm);
    }

    /**
     * Creates a payment exactly once per (user, Idempotency-Key).
     * Layer 1: DB lookup (replay returns the original result). Layer 2: Redis SET NX (blocks parallel duplicates).
     * Layer 3: DB unique constraint (last line of defence).
     */
    public PaymentResponse initiate(String username, boolean isAdmin, CreatePaymentRequest req, String idemKey) {
        var existing = txns.findByCreatedByAndIdempotencyKey(username, idemKey);
        if (existing.isPresent()) return PaymentResponse.from(existing.get());

        if (!idempotency.tryAcquire(username, idemKey)) {
            throw new ConflictException("A request with this Idempotency-Key is already being processed");
        }
        try {
            PaymentTransaction t = tx.execute(status -> doInitiate(username, isAdmin, req, idemKey));
            return PaymentResponse.from(t);
        } catch (DataIntegrityViolationException dup) {
            return txns.findByCreatedByAndIdempotencyKey(username, idemKey)
                    .map(PaymentResponse::from).orElseThrow(() -> dup);
        } catch (RuntimeException e) {
            idempotency.release(username, idemKey);   // failed before commit: allow the client to retry
            throw e;
        }
    }

    // Runs inside ONE database transaction: balance change + ledger + status + outbox events all commit or all roll back.
    private PaymentTransaction doInitiate(String username, boolean isAdmin, CreatePaymentRequest req, String idemKey) {
        if (req.fromAccount().equals(req.toAccount())) {
            throw new BadRequestException("fromAccount and toAccount must be different");
        }
        Account from = accounts.findByAccountNumber(req.fromAccount())
                .orElseThrow(() -> new NotFoundException("Unknown account " + req.fromAccount()));
        Account to = accounts.findByAccountNumber(req.toAccount())
                .orElseThrow(() -> new NotFoundException("Unknown account " + req.toAccount()));
        if (!isAdmin && !from.getOwnerUsername().equals(username)) {
            throw new AccessDeniedException("You can only pay from your own account");
        }

        FailureMode mode = req.failureMode() == null ? FailureMode.NONE : req.failureMode();
        BigDecimal amount = req.amount();

        PaymentTransaction t = PaymentTransaction.create(username, idemKey, from.getAccountNumber(),
                to.getAccountNumber(), amount, mode);
        txns.save(t);
        outbox.record(t.getTxnId(), "PAYMENT_INITIATED",
                Map.of("from", t.getFromAccount(), "to", t.getToAccount(), "amount", amount, "failureMode", mode.name()));

        from.debit(amount);
        accounts.save(from);
        ledger.save(new LedgerEntry(t.getTxnId(), from.getAccountNumber(), Direction.DEBIT, amount));
        t.setStatus(TransactionStatus.DEBITED);
        outbox.record(t.getTxnId(), "DEBITED", Map.of("account", from.getAccountNumber()));

        if (mode == FailureMode.NONE) {
            // Simulated bank answers immediately.
            to.credit(amount);
            accounts.save(to);
            ledger.save(new LedgerEntry(t.getTxnId(), to.getAccountNumber(), Direction.CREDIT, amount));
            outbox.record(t.getTxnId(), "CREDITED", Map.of("account", to.getAccountNumber()));
            t.setStatus(TransactionStatus.COMPLETED);
            outbox.record(t.getTxnId(), "COMPLETED", Map.of());
        }
        // BANK_TIMEOUT: the bank never answers. No more events are sent, the processor's SLA timer will notice.
        return txns.save(t);
    }

    /** Compensating action (saga): give the money back to the payer. Safe to call twice. */
    @Transactional
    public PaymentResponse reverse(String txnId, String reason, String actor) {
        PaymentTransaction t = txns.findByTxnId(txnId).orElseThrow(() -> new NotFoundException("Unknown transaction " + txnId));
        if (t.getStatus() == TransactionStatus.REVERSED) return PaymentResponse.from(t);   // idempotent
        if (t.getStatus() != TransactionStatus.DEBITED) {
            throw new ConflictException("Only DEBITED transactions can be reversed (current status: " + t.getStatus() + ")");
        }
        Account from = accounts.findByAccountNumber(t.getFromAccount())
                .orElseThrow(() -> new NotFoundException("Unknown account " + t.getFromAccount()));
        from.credit(t.getAmount());
        accounts.save(from);
        ledger.save(new LedgerEntry(t.getTxnId(), from.getAccountNumber(), Direction.CREDIT, t.getAmount()));
        t.setStatus(TransactionStatus.REVERSED);
        t.setFailureReason(reason);
        txns.save(t);
        outbox.record(t.getTxnId(), "REVERSED", Map.of("reason", String.valueOf(reason), "by", actor));
        log.info("Transaction {} reversed by {}", txnId, actor);
        return PaymentResponse.from(t);
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(String txnId, String username, boolean staff) {
        PaymentTransaction t = txns.findByTxnId(txnId).orElseThrow(() -> new NotFoundException("Unknown transaction " + txnId));
        if (!staff && !t.getCreatedBy().equals(username)) {
            throw new NotFoundException("Unknown transaction " + txnId);   // 404, not 403: do not reveal it exists
        }
        return PaymentResponse.from(t);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> list(String username, boolean staff, int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        var page = PageRequest.of(0, size);
        var rows = staff ? txns.findAllByOrderByCreatedAtDesc(page) : txns.findByCreatedByOrderByCreatedAtDesc(username, page);
        return rows.stream().map(PaymentResponse::from).toList();
    }
}
