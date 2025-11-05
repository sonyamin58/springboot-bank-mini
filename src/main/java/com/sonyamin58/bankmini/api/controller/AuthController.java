package com.sonyamin58.bankmini.api.controller;

import com.sonyamin58.bankmini.api.dto.request.LoginRequest;
import com.sonyamin58.bankmini.api.dto.request.RefreshTokenRequest;
import com.sonyamin58.bankmini.api.dto.request.RegisterRequest;
import com.sonyamin58.bankmini.api.dto.response.AuthResponse;
import com.sonyamin58.bankmini.api.dto.response.JwtResponse;
import com.sonyamin58.bankmini.api.exception.UserAlreadyExistsException;
import com.sonyamin58.bankmini.api.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "API for user registration and login")
public class AuthController {
    private final AuthService authService;
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Register a new user account")
    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup (@Valid @RequestBody RegisterRequest registerRequest) throws UserAlreadyExistsException {
        AuthResponse authResponse = authService.register(registerRequest);
        return ResponseEntity.ok(authResponse);
    }

    @Operation(summary = "Login user and get authentication tokens (access and refresh)")
    @PostMapping("/signin")
    public ResponseEntity<JwtResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        JwtResponse response = authService.login(loginRequest);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @Operation(summary = "Refresh access token using a valid refresh token")
    @PostMapping("/refresh-token")
    public ResponseEntity<JwtResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest refreshTokenRequest) {
        JwtResponse response = authService.refresh(refreshTokenRequest.getRefreshToken());
        return new ResponseEntity<>(response, HttpStatus.OK);
    }
}
