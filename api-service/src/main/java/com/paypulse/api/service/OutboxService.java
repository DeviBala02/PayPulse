package com.paypulse.api.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.api.config.KafkaTopicsConfig;
import com.paypulse.api.domain.OutboxEvent;
import com.paypulse.api.repo.OutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Saves an event row in the caller's DB transaction. OutboxPublisher sends it to Kafka afterwards. */
@Service
public class OutboxService {
    private final OutboxRepository repo;
    private final ObjectMapper mapper;

    public OutboxService(OutboxRepository repo, ObjectMapper mapper) {
        this.repo = repo;
        this.mapper = mapper;
    }

    // MANDATORY = must be called inside an existing transaction, otherwise the outbox pattern would be pointless.
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String txnId, String type, Map<String, Object> data) {
        String eventId = UUID.randomUUID().toString();
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("eventId", eventId);
        message.put("txnId", txnId);
        message.put("type", type);
        message.put("ts", Instant.now().toString());
        message.put("data", data);
        try {
            repo.save(new OutboxEvent(eventId, txnId, KafkaTopicsConfig.EVENTS, mapper.writeValueAsString(message)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise event", e);
        }
    }
}
