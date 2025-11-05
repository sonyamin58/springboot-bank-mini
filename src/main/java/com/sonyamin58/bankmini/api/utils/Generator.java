package com.sonyamin58.bankmini.api.utils;

import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class Generator {

    public String generateUniqueAccountNumber() {
        // Implement logic to generate unique account number, e.g., using UUID or a sequence
        // For production, ensure true uniqueness and collision handling.
        return "JAVA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
