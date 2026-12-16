package com.paypulse.processor.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.processor.config.KafkaConfig;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import java.util.Map;

/** Sends commands to api-service over Kafka. The processor never touches the MySQL ledger directly. */
@Service
public class CommandPublisher {
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;

    public CommandPublisher(KafkaTemplate<String, String> kafka, ObjectMapper mapper) {
        this.kafka = kafka;
        this.mapper = mapper;
    }

    public void requestReversal(String txnId, String reason) {
        try {
            String json = mapper.writeValueAsString(Map.of("command", "REVERSE", "txnId", txnId, "reason", reason, "source", "AUTO"));
            kafka.send(KafkaConfig.COMMANDS, txnId, json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
