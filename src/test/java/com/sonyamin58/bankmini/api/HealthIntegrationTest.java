package com.sonyamin58.bankmini.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Health Module Integration Tests")
class HealthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ConnectionFactory connectionFactory;

    @MockBean
    private StringRedisTemplate stringRedisTemplate;

    private RedisConnectionFactory redisConnectionFactory;
    private RedisConnection redisConnection;
    private Connection rabbitConnection;

    @BeforeEach
    void setupMocks() {
        redisConnectionFactory = mock(RedisConnectionFactory.class);
        redisConnection = mock(RedisConnection.class);
        rabbitConnection = mock(Connection.class);

        // Default: all services healthy
        when(connectionFactory.createConnection()).thenReturn(rabbitConnection);
        when(rabbitConnection.isOpen()).thenReturn(true);

        when(stringRedisTemplate.getConnectionFactory()).thenReturn(redisConnectionFactory);
        when(redisConnectionFactory.getConnection()).thenReturn(redisConnection);
        when(redisConnection.ping()).thenReturn("PONG");
    }

    @Nested
    @DisplayName("Aggregate health")
    class OverallHealth {
        @Test
        @DisplayName("HEALTH-001: Should return overall health UP when dependencies respond")
        void testOverallHealthUp() throws Exception {
            mockMvc.perform(get("/api/health/summary").accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data.database").value("UP"))
                    .andExpect(jsonPath("$.data.rabbitmq").value("UP"))
                    .andExpect(jsonPath("$.data.redis").value("UP"));
        }
    }

    @Nested
    @DisplayName("RabbitMQ health")
    class RabbitHealth {
        @Test
        @DisplayName("HEALTH-002: Should report RabbitMQ DOWN when connection fails")
        void testRabbitDown() throws Exception {
            when(connectionFactory.createConnection()).thenThrow(new RuntimeException("Rabbit unavailable"));

            mockMvc.perform(get("/api/health/rabbitmq").accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value(false))
                    .andExpect(jsonPath("$.data.status").value("DOWN"))
                    .andExpect(jsonPath("$.data.error").value("Rabbit unavailable"));
        }
    }

    @Nested
    @DisplayName("Redis health")
    class RedisHealth {
        @Test
        @DisplayName("HEALTH-003: Should report Redis DOWN when ping fails")
        void testRedisDown() throws Exception {
            when(redisConnectionFactory.getConnection()).thenReturn(redisConnection);
            when(redisConnection.ping()).thenReturn("FAIL");

            mockMvc.perform(get("/api/health/redis").accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value(false))
                    .andExpect(jsonPath("$.data.status").value("DOWN"));
        }

        @Test
        @DisplayName("HEALTH-004: Should report Redis DOWN when connection is absent")
        void testRedisNoConnection() throws Exception {
            when(redisConnectionFactory.getConnection()).thenReturn(null);

            mockMvc.perform(get("/api/health/redis").accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value(false))
                    .andExpect(jsonPath("$.data.status").value("DOWN"))
                    .andExpect(jsonPath("$.data.error").exists());
        }
    }
}
