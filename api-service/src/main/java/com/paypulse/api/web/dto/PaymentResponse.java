package com.paypulse.api.web.dto;

import com.paypulse.api.domain.FailureMode;
import com.paypulse.api.domain.PaymentTransaction;
import com.paypulse.api.domain.TransactionStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(String txnId, String fromAccount, String toAccount, BigDecimal amount,
                              TransactionStatus status, FailureMode failureMode, String failureReason,
                              String createdBy, Instant createdAt, Instant updatedAt) {
    public static PaymentResponse from(PaymentTransaction t) {
        return new PaymentResponse(t.getTxnId(), t.getFromAccount(), t.getToAccount(), t.getAmount(), t.getStatus(),
                t.getFailureMode(), t.getFailureReason(), t.getCreatedBy(), t.getCreatedAt(), t.getUpdatedAt());
    }
}
