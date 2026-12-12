package com.paypulse.api.service;

import com.paypulse.api.domain.Direction;
import com.paypulse.api.domain.TransactionStatus;
import com.paypulse.api.repo.PaymentTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Cross-checks the transaction table against the ledger and reports anything that does not add up. */
@Service
public class ReconciliationService {
    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    public record Mismatch(String txnId, String type, String detail) {}
    public record Report(Instant checkedAt, List<Mismatch> mismatches) {}

    private final PaymentTransactionRepository txns;
    private final long stuckAfterSeconds;

    public ReconciliationService(PaymentTransactionRepository txns,
                                 @Value("${paypulse.reconciliation.stuck-after-seconds}") long stuckAfterSeconds) {
        this.txns = txns;
        this.stuckAfterSeconds = stuckAfterSeconds;
    }

    @Transactional(readOnly = true)
    public Report run() {
        List<Mismatch> found = new ArrayList<>();
        txns.findWithoutLedgerEntry(TransactionStatus.COMPLETED, Direction.CREDIT).forEach(t ->
                found.add(new Mismatch(t.getTxnId(), "MISSING_CREDIT", "COMPLETED but no credit ledger entry")));
        txns.findWithoutLedgerEntry(TransactionStatus.REVERSED, Direction.CREDIT).forEach(t ->
                found.add(new Mismatch(t.getTxnId(), "MISSING_REVERSAL_CREDIT", "REVERSED but payer was not refunded in the ledger")));
        Instant cutoff = Instant.now().minus(stuckAfterSeconds, ChronoUnit.SECONDS);
        txns.findByStatusAndUpdatedAtBefore(TransactionStatus.DEBITED, cutoff).forEach(t ->
                found.add(new Mismatch(t.getTxnId(), "STUCK_DEBITED", "Debited more than " + stuckAfterSeconds + "s ago, no credit or reversal")));
        return new Report(Instant.now(), found);
    }

    @Scheduled(fixedDelayString = "${paypulse.reconciliation.interval-ms}", initialDelayString = "${paypulse.reconciliation.interval-ms}")
    public void scheduledRun() {
        Report r = run();
        if (r.mismatches().isEmpty()) log.info("Reconciliation OK");
        else log.warn("Reconciliation found {} mismatch(es): {}", r.mismatches().size(), r.mismatches());
    }
}
