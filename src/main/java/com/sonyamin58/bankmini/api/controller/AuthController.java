package com.sonyamin58.bankmini.api.controller;

import com.sonyamin58.bankmini.api.dto.request.LoginRequest;
import com.sonyamin58.bankmini.api.dto.request.RefreshTokenRequest;
import com.sonyamin58.bankmini.api.dto.request.RegisterRequest;
import com.sonyamin58.bankmini.api.dto.response.ApiResponse;
import com.sonyamin58.bankmini.api.dto.response.AuthResponse;
import com.sonyamin58.bankmini.api.dto.response.JwtResponse;
import com.sonyamin58.bankmini.api.exception.UserAlreadyExistsException;
import com.sonyamin58.bankmini.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "API for user registration and login")
public class AuthController {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Register a new user account")
    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<AuthResponse>> signup (@Valid @RequestBody RegisterRequest registerRequest) throws UserAlreadyExistsException {
        LOGGER.info("AuthController signup request: {}", registerRequest);
        AuthResponse authResponse = authService.register(registerRequest);
        return ResponseEntity.ok(ApiResponse.success(authResponse, "Success"));
    }

    @Operation(summary = "Login user and get authentication tokens (access and refresh)")
    @PostMapping("/signin")
    public ResponseEntity<ApiResponse<JwtResponse>> login(@Valid @RequestBody LoginRequest loginRequest) {
        LOGGER.info("AuthController signin request: {}", loginRequest);
        JwtResponse response = authService.login(loginRequest);
        return new ResponseEntity<>(ApiResponse.success(response, "Success"), HttpStatus.OK);
    }

    @Operation(summary = "Refresh access token using a valid refresh token")
    @PostMapping("/refresh-token")
    public ResponseEntity<ApiResponse<JwtResponse>> refreshToken(@Valid @RequestBody RefreshTokenRequest refreshTokenRequest) {
        JwtResponse response = authService.refresh(refreshTokenRequest.getRefreshToken());
        return new ResponseEntity<>(ApiResponse.success(response, "Success"), HttpStatus.OK);
    }
}
