package com.sonyamin58.bankmini.api.service;

import com.sonyamin58.bankmini.api.exception.LoginRateLimitException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
public class LoginRateLimiter {
    private static final int MAX_ATTEMPTS = 3;
    private static final Duration WINDOW = Duration.ofMinutes(10);

    private static final Logger LOGGER = LoggerFactory.getLogger(LoginRateLimiter.class);

    private final StringRedisTemplate redisTemplate;

    public LoginRateLimiter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void checkAndConsume(String username) {
        String key = "login:attempts:" + username;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, WINDOW.toMinutes(), TimeUnit.MINUTES);
            }
            if (count != null && count > MAX_ATTEMPTS) {
                throw new LoginRateLimitException("Too many login attempts. Please try again after 10 minutes.");
            }
        } catch (Exception ex) {
            LOGGER.warn("Rate limiter degraded, Redis unavailable: {}", ex.getMessage());
            // fallback: allow login to proceed to avoid lockout when Redis down
        }
    }

    public void reset(String username) {
        String key = "login:attempts:" + username;
        try {
            redisTemplate.delete(key);
        } catch (Exception ex) {
            LOGGER.warn("Failed to reset rate limit key {}: {}", key, ex.getMessage());
        }
    }
}
