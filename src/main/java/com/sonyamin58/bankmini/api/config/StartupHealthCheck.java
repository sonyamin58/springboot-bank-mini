package com.sonyamin58.bankmini.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

@Component
@Profile("!test")
public class StartupHealthCheck implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(StartupHealthCheck.class);

    private final DataSource dataSource;
    private final StringRedisTemplate stringRedisTemplate;

    public StartupHealthCheck(DataSource dataSource, StringRedisTemplate stringRedisTemplate) {
        this.dataSource = dataSource;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        checkDatabase();
        checkRedis();
    }

    private void checkDatabase() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            boolean valid = connection.isValid(2);
            if (!valid) {
                throw new IllegalStateException("Database connection is not valid at startup");
            }
            LOGGER.info("Startup check: Database connection OK");
        }
    }

    private void checkRedis() throws Exception {
        int maxAttempts = 5;
        int attempt = 0;
        
        var factory = stringRedisTemplate.getConnectionFactory();
        if (factory == null) {
            throw new IllegalStateException("No Redis connection factory");
        }
        String host = "unknown";
        Integer port = null;
        if (factory instanceof LettuceConnectionFactory lettuceFactory) {
            host = lettuceFactory.getHostName();
            port = lettuceFactory.getPort();
        }

        LOGGER.info("Startup check: Redis config, host={}, port={}", host, port);
        while (attempt < maxAttempts) {
            attempt++;
            try {   
                try (var connection = factory.getConnection()) {
                    if (connection == null) {
                        throw new IllegalStateException("No Redis connection");
                    }
                    LOGGER.info("Startup check: Redis attempt {}/{}, host={}, port={}", attempt, maxAttempts, host, port);
                    String ping = connection.ping();
                    if (!"PONG".equalsIgnoreCase(ping)) {
                        throw new IllegalStateException("Redis ping failed: " + ping);
                    }
                    LOGGER.info("Startup check: Redis connection OK (attempt {}/{})", attempt, maxAttempts);
                    return;
                }
            } catch (Exception ex) {
                LOGGER.warn("Startup check: Redis attempt {}/{} failed: {}", attempt, maxAttempts, ex.getMessage());
                if (attempt >= maxAttempts) {
                    LOGGER.error("Startup check: Redis connection failed after {} attempts", maxAttempts, ex);
                    throw ex;
                }
                Thread.sleep(3000);
            }
        }
    }
}
