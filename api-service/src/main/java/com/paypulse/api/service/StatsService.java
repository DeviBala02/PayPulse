package com.paypulse.api.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paypulse.api.domain.TransactionStatus;
import com.paypulse.api.repo.PaymentTransactionRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Dashboard counters, cached in Redis for 5 seconds so a busy dashboard does not hammer MySQL. */
@Service
public class StatsService {
    private static final String CACHE_KEY = "cache:stats";
    private final PaymentTransactionRepository txns;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;

    public StatsService(PaymentTransactionRepository txns, StringRedisTemplate redis, ObjectMapper mapper) {
        this.txns = txns;
        this.redis = redis;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Map<String, Long> statusCounts() {
        String cached = redis.opsForValue().get(CACHE_KEY);
        if (cached != null) {
            try {
                return mapper.readValue(cached, new TypeReference<Map<String, Long>>() {});
            } catch (JsonProcessingException ignored) {
                // fall through and recompute
            }
        }
        Map<String, Long> result = new LinkedHashMap<>();
        for (TransactionStatus s : TransactionStatus.values()) result.put(s.name(), 0L);
        for (Object[] row : txns.countGroupedByStatus()) {
            result.put(((TransactionStatus) row[0]).name(), (Long) row[1]);
        }
        try {
            redis.opsForValue().set(CACHE_KEY, mapper.writeValueAsString(result), Duration.ofSeconds(5));
        } catch (JsonProcessingException ignored) {
            // caching is best effort
        }
        return result;
    }
}
