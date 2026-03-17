package com.sonyamin58.bankmini.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import com.sonyamin58.bankmini.api.dto.response.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/health")
@Tag(name = "Health", description = "Health checks for infrastructure dependencies")
public class HealthController {

    private final DataSource dataSource;
    private final ConnectionFactory connectionFactory;
    private final StringRedisTemplate stringRedisTemplate;

    public HealthController(DataSource dataSource, ConnectionFactory connectionFactory, StringRedisTemplate stringRedisTemplate) {
        this.dataSource = dataSource;
        this.connectionFactory = connectionFactory;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Operation(summary = "Aggregate health: database, redis (if any), rabbitmq")
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<Map<String, Object>>> overallHealth() {
        HealthResult db = checkDatabase();
        HealthResult rabbit = checkRabbit();

        boolean allUp = db.isUp && rabbit.isUp;

        Map<String, Object> data = new HashMap<>();
        data.put("database", db.status);
        data.put("rabbitmq", rabbit.status);
        data.put("redis", checkRedis().status);

        HttpStatus status = allUp ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status)
                .body(ApiResponse.<Map<String, Object>>builder()
                        .status(allUp)
                        .message(allUp ? "Successfully health" : "One or more dependencies are down")
                        .data(data)
                        .build());
    }

    @Operation(summary = "Check database connectivity")
    @GetMapping("/database")
    public ResponseEntity<ApiResponse<Map<String, Object>>> databaseHealth() {
        HealthResult result = checkDatabase();
        Map<String, Object> body = new HashMap<>();
        body.put("status", result.status);
        result.error.ifPresent(err -> body.put("error", err));
        return ResponseEntity.status(result.httpStatus.value())
                .body(ApiResponse.<Map<String, Object>>builder()
                        .status(result.isUp)
                        .message(result.isUp ? "DB OK" : "DB DOWN")
                        .data(body)
                        .build());
    }

    @Operation(summary = "Check RabbitMQ connectivity")
    @GetMapping("/rabbitmq")
    public ResponseEntity<ApiResponse<Map<String, Object>>> rabbitHealth() {
        HealthResult result = checkRabbit();
        Map<String, Object> body = new HashMap<>();
        body.put("status", result.status);
        result.error.ifPresent(err -> body.put("error", err));
        return ResponseEntity.status(result.httpStatus.value())
                .body(ApiResponse.<Map<String, Object>>builder()
                        .status(result.isUp)
                        .message(result.isUp ? "RabbitMQ OK" : "RabbitMQ DOWN")
                        .data(body)
                        .build());
    }

    @Operation(summary = "Check Redis connectivity")
    @GetMapping("/redis")
    public ResponseEntity<ApiResponse<Map<String, Object>>> redisHealth() {
        HealthResult result = checkRedis();
        Map<String, Object> body = new HashMap<>();
        body.put("status", result.status);
        result.error.ifPresent(err -> body.put("error", err));
        return ResponseEntity.status(result.httpStatus.value())
                .body(ApiResponse.<Map<String, Object>>builder()
                        .status(result.isUp)
                        .message(result.isUp ? "Redis OK" : "Redis DOWN")
                        .data(body)
                        .build());
    }

    private HealthResult checkDatabase() {
        try (Connection connection = dataSource.getConnection()) {
            boolean valid = connection.isValid(2);
            return valid
                    ? HealthResult.up("UP")
                    : HealthResult.down("DOWN", null);
        } catch (SQLException ex) {
            return HealthResult.down("DOWN", ex.getMessage());
        }
    }

    private HealthResult checkRabbit() {
        try (var connection = connectionFactory.createConnection()) {
            boolean open = connection.isOpen();
            return open
                    ? HealthResult.up("UP")
                    : HealthResult.down("DOWN", null);
        } catch (Exception ex) {
            return HealthResult.down("DOWN", ex.getMessage());
        }
    }

    private HealthResult checkRedis() {
        try {
            var factory = stringRedisTemplate.getConnectionFactory();
            if (factory == null) {
                return HealthResult.down("DOWN", "No Redis connection factory");
            }
            try (var connection = factory.getConnection()) {
                if (connection == null) {
                    return HealthResult.down("DOWN", "No Redis connection");
                }
                String ping = connection.ping();
                boolean ok = "PONG".equalsIgnoreCase(ping);
                return ok ? HealthResult.up("UP") : HealthResult.down("DOWN", "Ping failed");
            }
        } catch (Exception ex) {
            return HealthResult.down("DOWN", ex.getMessage());
        }
    }

    private static class HealthResult {
        final boolean isUp;
        final String status;
        final HttpStatus httpStatus;
        final Optional<String> error;

        private HealthResult(boolean isUp, String status, HttpStatus httpStatus, String error) {
            this.isUp = isUp;
            this.status = status;
            this.httpStatus = httpStatus;
            this.error = Optional.ofNullable(error);
        }

        static HealthResult up(String status) {
            return new HealthResult(true, status, HttpStatus.OK, null);
        }

        static HealthResult down(String status, String error) {
            return new HealthResult(false, status, HttpStatus.SERVICE_UNAVAILABLE, error);
        }
    }
}
