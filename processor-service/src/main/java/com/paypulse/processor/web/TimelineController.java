package com.paypulse.processor.web;

import com.paypulse.processor.model.TimelineDocument;
import com.paypulse.processor.service.TimelineService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/timeline")
public class TimelineController {
    private final TimelineService timeline;

    public TimelineController(TimelineService timeline) { this.timeline = timeline; }

    @GetMapping("/{txnId}")
    @PreAuthorize("hasAnyRole('OPS_ENGINEER','ADMIN')")
    public TimelineDocument get(@PathVariable String txnId) {
        return timeline.find(txnId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No timeline for " + txnId));
    }
}
