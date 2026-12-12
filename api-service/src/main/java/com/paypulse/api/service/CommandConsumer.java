package com.paypulse.api.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.api.config.KafkaTopicsConfig;
import com.paypulse.api.exception.ApiExceptions.ConflictException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Listens for remediation commands sent by the processor-service (for example: REVERSE this transaction). */
@Component
public class CommandConsumer {
    private static final Logger log = LoggerFactory.getLogger(CommandConsumer.class);
    private final PaymentService payments;
    private final ObjectMapper mapper;

    public CommandConsumer(PaymentService payments, ObjectMapper mapper) {
        this.payments = payments;
        this.mapper = mapper;
    }

    @KafkaListener(topics = KafkaTopicsConfig.COMMANDS)
    public void onCommand(String json) throws Exception {
        JsonNode node = mapper.readTree(json);
        if ("REVERSE".equals(node.path("command").asText())) {
            String txnId = node.path("txnId").asText();
            try {
                payments.reverse(txnId, node.path("reason").asText("auto remediation"), "auto-remediation");
            } catch (ConflictException e) {
                log.info("Reverse command for {} ignored: {}", txnId, e.getMessage());   // already handled or not reversible
            }
        } else {
            log.warn("Unknown command ignored: {}", json);
        }
    }
}
