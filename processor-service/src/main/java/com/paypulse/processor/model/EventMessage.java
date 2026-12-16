package com.paypulse.processor.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;

/** The JSON shape published by api-service on the payment.events topic. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EventMessage(String eventId, String txnId, String type, String ts, Map<String, Object> data) {}
