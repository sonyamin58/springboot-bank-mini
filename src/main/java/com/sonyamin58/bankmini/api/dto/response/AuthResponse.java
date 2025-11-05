package com.sonyamin58.bankmini.api.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {
    private String username;
    private String isVerified;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String message;
}
