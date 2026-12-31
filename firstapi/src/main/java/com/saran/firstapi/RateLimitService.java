package com.saran.firstapi;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class RateLimitService {

    private static final int MAX_REQUESTS = 5;
    private static final int WINDOW_SECONDS = 60;
    private static final String KEY_PREFIX = "ratelimit:";

    private final StringRedisTemplate stringRedisTemplate;

    public RateLimitService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public boolean isAllowed(String clientId) {
        String redisKey = KEY_PREFIX + clientId;
        try {
            Long count = stringRedisTemplate.opsForValue().increment(redisKey);
            if (count == null) {
                System.out.println("RATE LIMIT -> count was null for " + redisKey);
                return true;
            }
            if (count == 1L) {
                stringRedisTemplate.expire(redisKey, Duration.ofSeconds(WINDOW_SECONDS));
            }
            boolean allowed = count <= MAX_REQUESTS;
            System.out.println("RATE LIMIT -> " + redisKey
                    + " (" + count + "/" + MAX_REQUESTS + ") "
                    + (allowed ? "ALLOWED" : "BLOCKED 429"));
            return allowed;
        } catch (Exception ex) {
            System.out.println("REDIS RATE LIMIT SKIPPED -> "
                    + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            return true;
        }
    }

    public int getMaxRequests() {
        return MAX_REQUESTS;
    }

    public int getWindowSeconds() {
        return WINDOW_SECONDS;
    }
}