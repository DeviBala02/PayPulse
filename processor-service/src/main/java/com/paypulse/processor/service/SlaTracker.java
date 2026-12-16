package com.paypulse.processor.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * SLA deadlines in a Redis sorted set: member = txnId, score = deadline (epoch millis).
 * "Which payments are overdue?" is a single range query. ZREM returns 1 for exactly one caller,
 * so if you run several processor copies, each overdue payment is handled once.
 */
@Service
public class SlaTracker {
    private static final String KEY = "sla:deadlines";
    private final StringRedisTemplate redis;
    private final long slaMillis;

    public SlaTracker(StringRedisTemplate redis, @Value("${paypulse.sla.seconds}") long slaSeconds) {
        this.redis = redis;
        this.slaMillis = slaSeconds * 1000;
    }

    public void arm(String txnId) {
        redis.opsForZSet().add(KEY, txnId, System.currentTimeMillis() + slaMillis);
    }

    public void disarm(String txnId) {
        redis.opsForZSet().remove(KEY, txnId);
    }

    /** Returns payments whose deadline passed and removes them from the set (claims them). */
    public List<String> claimExpired() {
        Set<String> due = redis.opsForZSet().rangeByScore(KEY, 0, System.currentTimeMillis());
        List<String> claimed = new ArrayList<>();
        if (due == null) return claimed;
        for (String txnId : due) {
            Long removed = redis.opsForZSet().remove(KEY, txnId);
            if (removed != null && removed > 0) claimed.add(txnId);
        }
        return claimed;
    }
}
