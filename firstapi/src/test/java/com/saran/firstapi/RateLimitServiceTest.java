package com.saran.firstapi;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private RateLimitService rateLimitService;

    @Test
    void firstApiRequestIsAllowedAndSetsExpiry() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("ratelimit:rahul")).thenReturn(1L);

        var result = rateLimitService.checkApiLimit("rahul");

        assertTrue(result.allowed());
        assertEquals(0L, result.retryAfterSeconds());
        verify(stringRedisTemplate).expire("ratelimit:rahul", Duration.ofSeconds(60));
        verify(stringRedisTemplate, never()).getExpire(anyString(), any(TimeUnit.class));
    }

    @Test
    void authRequestOverLimitReturns429WithRemainingTtl() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("ratelimit:auth:127.0.0.1")).thenReturn(11L);
        when(stringRedisTemplate.getExpire("ratelimit:auth:127.0.0.1", TimeUnit.SECONDS)).thenReturn(43L);

        var result = rateLimitService.checkAuthLimit("127.0.0.1");

        assertFalse(result.allowed());
        assertEquals(43L, result.retryAfterSeconds());
    }

    @Test
    void blockedRequestWithoutExpirySelfHealsWindow() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("ratelimit:rahul")).thenReturn(61L);
        when(stringRedisTemplate.getExpire("ratelimit:rahul", TimeUnit.SECONDS)).thenReturn(-1L);

        var result = rateLimitService.checkApiLimit("rahul");

        assertFalse(result.allowed());
        assertEquals(60L, result.retryAfterSeconds());
        verify(stringRedisTemplate).expire("ratelimit:rahul", Duration.ofSeconds(60));
    }

    @Test
    void redisFailureFailsOpen() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.increment("ratelimit:rahul")).thenThrow(new RuntimeException("Redis down"));

        var result = rateLimitService.checkApiLimit("rahul");

        assertTrue(result.allowed());
        assertEquals(0L, result.retryAfterSeconds());
    }
}