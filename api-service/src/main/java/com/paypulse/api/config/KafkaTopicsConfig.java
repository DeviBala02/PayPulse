package com.paypulse.api.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicsConfig {
    public static final String EVENTS = "payment.events";
    public static final String COMMANDS = "payment.commands";

    @Bean NewTopic eventsTopic() { return TopicBuilder.name(EVENTS).partitions(3).replicas(1).build(); }
    @Bean NewTopic commandsTopic() { return TopicBuilder.name(COMMANDS).partitions(3).replicas(1).build(); }
}
