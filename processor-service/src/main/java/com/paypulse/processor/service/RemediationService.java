package com.paypulse.processor.service;

import org.springframework.stereotype.Service;

/** The "brain": decides what to do about a stuck payment and explains why it is stuck. Pure logic, easy to unit test. */
@Service
public class RemediationService {

    public enum Action { AUTO_REVERSE, ESCALATE }

    /** Money left the payer but nothing else happened: safe to refund automatically. Anything else needs a human. */
    public Action decide(String lastEvent) {
        return "DEBITED".equals(lastEvent) ? Action.AUTO_REVERSE : Action.ESCALATE;
    }

    public String explain(String lastEvent) {
        return switch (lastEvent == null ? "" : lastEvent) {
            case "PAYMENT_INITIATED" -> "Payment was created but the debit never happened (possible crash or timeout before debit).";
            case "DEBITED" -> "Payer was debited but the bank credit confirmation did not arrive within the SLA (likely bank/gateway timeout).";
            case "CREDITED" -> "Beneficiary was credited but the payment was never marked COMPLETED (state mismatch, needs review).";
            case "AUTO_REVERSE_REQUESTED" -> "An automatic reversal was requested but not confirmed in time (api-service may be down).";
            default -> "No further events arrived within the SLA after '" + lastEvent + "'.";
        };
    }
}
