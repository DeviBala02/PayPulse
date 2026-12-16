package com.paypulse.processor.job;

import com.paypulse.processor.model.TimelineEvent;
import com.paypulse.processor.service.CommandPublisher;
import com.paypulse.processor.service.RemediationService;
import com.paypulse.processor.service.RemediationService.Action;
import com.paypulse.processor.service.SlaTracker;
import com.paypulse.processor.service.TimelineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Every few seconds: find payments past their SLA, explain why, and either self-heal or escalate to ops. */
@Component
public class StuckDetector {
    private static final Logger log = LoggerFactory.getLogger(StuckDetector.class);
    private static final Set<String> FINISHED = Set.of("COMPLETED", "REVERSED", "FAILED");

    private final SlaTracker sla;
    private final TimelineService timeline;
    private final RemediationService remediation;
    private final CommandPublisher commands;
    private final boolean autoReverse;

    public StuckDetector(SlaTracker sla, TimelineService timeline, RemediationService remediation,
                         CommandPublisher commands, @Value("${paypulse.remediation.auto-reverse}") boolean autoReverse) {
        this.sla = sla;
        this.timeline = timeline;
        this.remediation = remediation;
        this.commands = commands;
        this.autoReverse = autoReverse;
    }

    @Scheduled(fixedDelayString = "${paypulse.sla.poll-ms}")
    public void scan() {
        for (String txnId : sla.claimExpired()) {
            try {
                handle(txnId);
            } catch (Exception ex) {
                log.error("Could not process stuck payment {}, re-arming timer", txnId, ex);
                sla.arm(txnId);   // never lose a stuck payment because of a temporary error
            }
        }
    }

    private void handle(String txnId) {
        var doc = timeline.find(txnId).orElse(null);
        if (doc == null) return;
        String last = doc.getStatus();
        if (FINISHED.contains(last)) return;   // finished while we were waiting

        String cause = remediation.explain(last);
        Action action = remediation.decide(last);
        log.warn("Payment {} is stuck after '{}'. Action: {}", txnId, last, action);

        timeline.append(txnId, event("STUCK_DETECTED", Map.of("lastEvent", String.valueOf(last), "rootCause", cause)));
        timeline.setRootCause(txnId, cause);

        if (action == Action.AUTO_REVERSE && autoReverse) {
            commands.requestReversal(txnId, cause);
            timeline.append(txnId, event("AUTO_REVERSE_REQUESTED", Map.of()));
            // Check again after one more SLA period. If the reversal never confirms, the next round
            // sees AUTO_REVERSE_REQUESTED as the last event and escalates to a human instead of looping.
            sla.arm(txnId);
        } else {
            timeline.append(txnId, event("ESCALATED_TO_OPS", Map.of("reason", cause)));
        }
    }

    private TimelineEvent event(String type, Map<String, Object> data) {
        return new TimelineEvent(UUID.randomUUID().toString(), type, Instant.now(), data);
    }
}
