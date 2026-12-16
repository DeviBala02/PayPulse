package com.paypulse.processor.service;

import com.paypulse.processor.service.RemediationService.Action;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RemediationServiceTest {
    private final RemediationService service = new RemediationService();

    @Test
    void debitedWithoutCreditIsReversedAutomatically() {
        assertEquals(Action.AUTO_REVERSE, service.decide("DEBITED"));
    }

    @Test
    void everythingElseIsEscalatedToAHuman() {
        assertEquals(Action.ESCALATE, service.decide("PAYMENT_INITIATED"));
        assertEquals(Action.ESCALATE, service.decide("CREDITED"));
        assertEquals(Action.ESCALATE, service.decide("AUTO_REVERSE_REQUESTED"));
        assertEquals(Action.ESCALATE, service.decide(null));
    }

    @Test
    void explanationsAreNeverEmpty() {
        for (String e : new String[]{"PAYMENT_INITIATED", "DEBITED", "CREDITED", "AUTO_REVERSE_REQUESTED", "SOMETHING_ELSE", null}) {
            assertFalse(service.explain(e).isBlank());
        }
    }
}
