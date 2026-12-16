package com.paypulse.processor.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {
    public static final String EVENTS = "payment.events";
    public static final String COMMANDS = "payment.commands";
    public static final String EVENTS_DLQ = "payment.events.dlq";

    /** A message that keeps failing is retried 3 times, then parked in the dead-letter topic so it cannot block the queue. */
    @Bean
    DefaultErrorHandler errorHandler(KafkaTemplate<String, String> template) {
        var recoverer = new DeadLetterPublishingRecoverer(template, (record, ex) -> new TopicPartition(EVENTS_DLQ, -1));
        var handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 3L));
        handler.addNotRetryableExceptions(JsonProcessingException.class);   // bad JSON will never fix itself: skip retries
        return handler;
    }

    @Bean NewTopic eventsDlqTopic() { return TopicBuilder.name(EVENTS_DLQ).partitions(1).replicas(1).build(); }
    @Bean NewTopic eventsTopic() { return TopicBuilder.name(EVENTS).partitions(3).replicas(1).build(); }
    @Bean NewTopic commandsTopic() { return TopicBuilder.name(COMMANDS).partitions(3).replicas(1).build(); }
}
