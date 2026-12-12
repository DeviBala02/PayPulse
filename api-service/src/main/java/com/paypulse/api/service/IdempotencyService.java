package com.paypulse.api.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;

/** Fast "have I seen this request?" check using Redis SET NX EX (atomic: only one caller can win). */
@Service
public class IdempotencyService {
    private final StringRedisTemplate redis;

    public IdempotencyService(StringRedisTemplate redis) { this.redis = redis; }

    private String key(String user, String idemKey) { return "idem:" + user + ":" + idemKey; }

    /** @return true if this caller is the first to claim the key. */
    public boolean tryAcquire(String user, String idemKey) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(user, idemKey), "1", Duration.ofHours(24)));
    }

    public void release(String user, String idemKey) { redis.delete(key(user, idemKey)); }
}
