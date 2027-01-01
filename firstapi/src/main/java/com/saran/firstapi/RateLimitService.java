package com.saran.firstapi;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Service
public class RateLimitService {

    private static final int NOTES_MAX_REQUESTS = 60;
    private static final int AUTH_MAX_REQUESTS = 10;
    private static final int WINDOW_SECONDS = 60;

    private final StringRedisTemplate stringRedisTemplate;

    public RateLimitService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public record RateLimitResult(boolean allowed, long retryAfterSeconds) {}

    public RateLimitResult checkApiLimit(String username) {
        return check("ratelimit:" + username, NOTES_MAX_REQUESTS, WINDOW_SECONDS);
    }

    public RateLimitResult checkAuthLimit(String clientIp) {
        return check("ratelimit:auth:" + clientIp, AUTH_MAX_REQUESTS, WINDOW_SECONDS);
    }

    private RateLimitResult check(String redisKey, int maxRequests, int windowSeconds) {
        try {
            Long count = stringRedisTemplate.opsForValue().increment(redisKey);
            if (count == null) {
                System.out.println("RATE LIMIT -> count was null for " + redisKey);
                return new RateLimitResult(true, 0);
            }
            if (count == 1L) {
                stringRedisTemplate.expire(redisKey, Duration.ofSeconds(windowSeconds));
            }
            if (count <= maxRequests) {
                System.out.println("RATE LIMIT -> " + redisKey
                        + " (" + count + "/" + maxRequests + ") ALLOWED");
                return new RateLimitResult(true, 0);
            }

            Long ttl = stringRedisTemplate.getExpire(redisKey, TimeUnit.SECONDS);
            long retryAfter;
            if (ttl == null || ttl == -2L) {
                retryAfter = windowSeconds;
            } else if (ttl == -1L) {
                stringRedisTemplate.expire(redisKey, Duration.ofSeconds(windowSeconds));
                retryAfter = windowSeconds;
            } else {
                retryAfter = Math.max(1L, ttl);
            }

            System.out.println("RATE LIMIT -> " + redisKey
                    + " (" + count + "/" + maxRequests + ") BLOCKED 429, retryAfter="
                    + retryAfter + "s");
            return new RateLimitResult(false, retryAfter);
        } catch (Exception ex) {
            System.out.println("REDIS RATE LIMIT SKIPPED -> "
                    + ex.getClass().getSimpleName() + ": " + ex.getMessage());
            if (ex.getCause() != null) {
                System.out.println("  CAUSE -> "
                        + ex.getCause().getClass().getSimpleName() + ": "
                        + ex.getCause().getMessage());
            }
            return new RateLimitResult(true, 0);
        }
    }

    public int getNotesMaxRequests() {
        return NOTES_MAX_REQUESTS;
    }

    public int getAuthMaxRequests() {
        return AUTH_MAX_REQUESTS;
    }

    public int getWindowSeconds() {
        return WINDOW_SECONDS;
    }
}