package com.paypulse.processor.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.processor.config.KafkaConfig;
import com.paypulse.processor.model.EventMessage;
import com.paypulse.processor.model.TimelineEvent;
import com.paypulse.processor.service.SlaTracker;
import com.paypulse.processor.service.TimelineService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.Map;

/** Reads every payment event: stores it in MongoDB and starts/stops the SLA timer in Redis. */
@Component
public class EventConsumer {
    private final ObjectMapper mapper;
    private final TimelineService timeline;
    private final SlaTracker sla;

    public EventConsumer(ObjectMapper mapper, TimelineService timeline, SlaTracker sla) {
        this.mapper = mapper;
        this.timeline = timeline;
        this.sla = sla;
    }

    @KafkaListener(topics = KafkaConfig.EVENTS)
    public void onEvent(String json) throws Exception {
        EventMessage e = mapper.readValue(json, EventMessage.class);   // bad JSON => exception => retry/DLQ rules apply
        timeline.append(e.txnId(), new TimelineEvent(e.eventId(), e.type(), Instant.parse(e.ts()),
                e.data() == null ? Map.of() : e.data()));
        switch (e.type()) {
            case "PAYMENT_INITIATED", "DEBITED" -> sla.arm(e.txnId());          // waiting for the next step
            case "COMPLETED", "REVERSED", "FAILED" -> sla.disarm(e.txnId());    // finished, stop the clock
            default -> { }
        }
    }
}
