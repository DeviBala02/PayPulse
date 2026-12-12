package com.paypulse.api.web;

import com.paypulse.api.service.PaymentService;
import com.paypulse.api.service.ReconciliationService;
import com.paypulse.api.service.StatsService;
import com.paypulse.api.security.AuthUtil;
import com.paypulse.api.web.dto.CreatePaymentRequest;
import com.paypulse.api.web.dto.PaymentResponse;
import com.paypulse.api.web.dto.ReverseRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class PaymentController {
    private final PaymentService payments;
    private final StatsService stats;
    private final ReconciliationService reconciliation;

    public PaymentController(PaymentService payments, StatsService stats, ReconciliationService reconciliation) {
        this.payments = payments;
        this.stats = stats;
        this.reconciliation = reconciliation;
    }

    @PostMapping("/payments")
    @PreAuthorize("hasAnyRole('MERCHANT','ADMIN')")
    public ResponseEntity<PaymentResponse> create(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                  @Valid @RequestBody CreatePaymentRequest body,
                                                  Authentication auth) {
        PaymentResponse r = payments.initiate(auth.getName(), AuthUtil.isAdmin(auth), body, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(r);
    }

    @GetMapping("/payments")
    public List<PaymentResponse> list(@RequestParam(defaultValue = "50") int limit, Authentication auth) {
        return payments.list(auth.getName(), AuthUtil.isStaff(auth), limit);
    }

    @GetMapping("/payments/{txnId}")
    public PaymentResponse get(@PathVariable String txnId, Authentication auth) {
        return payments.get(txnId, auth.getName(), AuthUtil.isStaff(auth));
    }

    @PostMapping("/payments/{txnId}/reverse")
    @PreAuthorize("hasAnyRole('OPS_ENGINEER','ADMIN')")
    public PaymentResponse reverse(@PathVariable String txnId,
                                   @RequestBody(required = false) ReverseRequest body,
                                   Authentication auth) {
        String reason = body != null && body.reason() != null ? body.reason() : "Manual reversal by ops";
        return payments.reverse(txnId, reason, auth.getName());
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('OPS_ENGINEER','ADMIN')")
    public Map<String, Long> stats() { return stats.statusCounts(); }

    @GetMapping("/reconciliation")
    @PreAuthorize("hasAnyRole('OPS_ENGINEER','ADMIN')")
    public ReconciliationService.Report reconciliation() { return reconciliation.run(); }
}
