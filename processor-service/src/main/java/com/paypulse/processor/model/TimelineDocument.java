package com.paypulse.processor.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** One MongoDB document per payment: the full story of what happened to it, in order. */
@Document(collection = "timelines")
public class TimelineDocument {
    @Id
    private String id;

    @Indexed(unique = true)
    private String txnId;

    private String status;        // type of the most recent event
    private String rootCause;     // filled in when a payment is detected as stuck
    private Instant updatedAt;
    private List<TimelineEvent> events = new ArrayList<>();

    public String getId() { return id; }
    public String getTxnId() { return txnId; }
    public String getStatus() { return status; }
    public String getRootCause() { return rootCause; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<TimelineEvent> getEvents() { return events; }
}
