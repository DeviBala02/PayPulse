package com.paypulse.processor.service;

import com.paypulse.processor.model.TimelineDocument;
import com.paypulse.processor.model.TimelineEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import java.time.Instant;
import java.util.Optional;

@Service
public class TimelineService {
    private static final Logger log = LoggerFactory.getLogger(TimelineService.class);
    private final MongoTemplate mongo;

    public TimelineService(MongoTemplate mongo) { this.mongo = mongo; }

    /**
     * Appends an event to the payment's timeline (creating the document if needed).
     * Idempotent: the query only matches when this eventId is NOT already in the array. If it is already there,
     * Mongo tries to insert a second document, the unique index on txnId rejects it, and we ignore the duplicate.
     * That makes Kafka's "at least once" delivery safe.
     */
    public void append(String txnId, TimelineEvent event) {
        Query q = new Query(Criteria.where("txnId").is(txnId).and("events.eventId").ne(event.eventId()));
        Update u = new Update().push("events", event).set("status", event.type()).set("updatedAt", Instant.now());
        try {
            mongo.upsert(q, u, TimelineDocument.class);
        } catch (DuplicateKeyException dup) {
            log.debug("Event {} already stored for {}, skipping", event.eventId(), txnId);
        }
    }

    public void setRootCause(String txnId, String rootCause) {
        mongo.updateFirst(new Query(Criteria.where("txnId").is(txnId)), new Update().set("rootCause", rootCause), TimelineDocument.class);
    }

    public Optional<TimelineDocument> find(String txnId) {
        return Optional.ofNullable(mongo.findOne(new Query(Criteria.where("txnId").is(txnId)), TimelineDocument.class));
    }
}
