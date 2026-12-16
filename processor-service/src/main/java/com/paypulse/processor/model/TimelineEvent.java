package com.paypulse.processor.model;

import java.time.Instant;
import java.util.Map;

public record TimelineEvent(String eventId, String type, Instant ts, Map<String, Object> data) {}
