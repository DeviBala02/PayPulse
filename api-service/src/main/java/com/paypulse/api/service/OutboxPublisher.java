package com.paypulse.api.service;

import com.paypulse.api.domain.OutboxEvent;
import com.paypulse.api.repo.OutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Background job: moves unsent outbox rows to Kafka, in order. If Kafka is down, rows simply wait. */
@Component
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private final OutboxRepository repo;
    private final KafkaTemplate<String, String> kafka;

    public OutboxPublisher(OutboxRepository repo, KafkaTemplate<String, String> kafka) {
        this.repo = repo;
        this.kafka = kafka;
    }

    @Scheduled(fixedDelayString = "${paypulse.outbox.poll-ms:500}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> batch = repo.findTop100ByPublishedFalseOrderByIdAsc();
        for (OutboxEvent e : batch) {
            try {
                // key = transaction id, so all events of one payment land in one partition, in order
                kafka.send(e.getTopic(), e.getAggregateId(), e.getPayload()).get(5, TimeUnit.SECONDS);
                e.markPublished();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                log.warn("Kafka publish failed, will retry next cycle: {}", ex.toString());
                return;   // stop here to keep ordering; the rest waits
            }
        }
    }

    /** Housekeeping: delete published rows older than 7 days. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanup() {
        int n = repo.deletePublishedBefore(Instant.now().minus(7, ChronoUnit.DAYS));
        if (n > 0) log.info("Outbox cleanup removed {} rows", n);
    }
}
