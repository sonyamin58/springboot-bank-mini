package com.sonyamin58.bankmini.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonyamin58.bankmini.api.dto.email.EmailMessage;
import com.sonyamin58.bankmini.api.dto.request.LoginRequest;
import com.sonyamin58.bankmini.api.dto.request.RefreshTokenRequest;
import com.sonyamin58.bankmini.api.dto.request.RegisterRequest;
import com.sonyamin58.bankmini.api.dto.response.JwtResponse;
import com.sonyamin58.bankmini.api.model.User;
import com.sonyamin58.bankmini.api.repository.UserRepository;
import com.sonyamin58.bankmini.api.utils.Constants;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Spy;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Authentication Module Integration Tests")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Spy
    private AmqpTemplate amqpTemplate; // Spy on RabbitMQ template

    @BeforeEach
    void setup() {
        // Clean up specific users to ensure fresh state for each test run
        userRepository.findByUsername("testuser").ifPresent(userRepository::delete);
        userRepository.findByUsername("existing_user").ifPresent(userRepository::delete);
        userRepository.findByEmail("test@email.com").ifPresent(userRepository::delete);
        userRepository.findByEmail("existing@email.com").ifPresent(userRepository::delete);

        // Reset spy before each test to clear previous RabbitMQ interactions
        reset(amqpTemplate);
    }

    @Nested
    @DisplayName("User Registration")
    class RegisterTests {

        @Test
        @DisplayName("AUTH-REGISTRATION-001: Should register a new user successfully and queue welcome email")
        void testRegisterSuccess() throws Exception {
            RegisterRequest request = new RegisterRequest("testuser", "test@email.com", "Password123!");

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.username").value("testuser"))
                    .andExpect(jsonPath("$.message").value("Registration successful"));

            User newUser = userRepository.findByUsername("testuser").orElse(null);
            assertNotNull(newUser);
            assertNotNull(newUser.getAccount());
            assertEquals("test@email.com", newUser.getEmail());

            // **Verify email message sent to RabbitMQ for successful registration**
            verify(amqpTemplate, times(1)).convertAndSend(
                    eq(Constants.EMAIL_NOTIFICATION_EXCHANGE),
                    eq(Constants.EMAIL_NOTIFICATION_ROUTING_KEY),
                    any(EmailMessage.class)
            );
        }

        @Test
        @DisplayName("AUTH-REGISTRATION-002: Should fail registration if username already exists")
        void testRegisterFailedUsernameExists() throws Exception {
            // Pre-register a user
            RegisterRequest existingUser = new RegisterRequest("existing_user", "unique@email.com", "Password123!");
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(existingUser)))
                    .andExpect(status().isCreated());
            reset(amqpTemplate); // Reset spy after setup

            // Attempt to register with the same username
            RegisterRequest request = new RegisterRequest("existing_user", "another@email.com", "NewPassword123!");
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Username already taken."));

            // Ensure no email was sent for failed registration
            verify(amqpTemplate, never()).convertAndSend(anyString(), anyString(), any(EmailMessage.class));
        }

        @Test
        @DisplayName("AUTH-REGISTRATION-003: Should fail registration if email already exists")
        void testRegisterFailedEmailExists() throws Exception {
            // Pre-register a user with existing email
            RegisterRequest existingEmailUser = new RegisterRequest("unique_user", "existing@email.com", "Password123!");
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(existingEmailUser)))
                    .andExpect(status().isCreated());
            reset(amqpTemplate); // Reset spy after setup

            // Attempt to register with the same email
            RegisterRequest request = new RegisterRequest("new_user", "existing@email.com", "NewPassword123!");
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Email already registered."));

            // Ensure no email was sent for failed registration
            verify(amqpTemplate, never()).convertAndSend(anyString(), anyString(), any(EmailMessage.class));
        }

        @Test
        @DisplayName("AUTH-REGISTRATION-004: Should fail registration with invalid input (e.g., blank fields)")
        void testRegisterFailedInvalidInput() throws Exception {
            RegisterRequest request = new RegisterRequest("", "", "short");

            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.username").exists())
                    .andExpect(jsonPath("$.email").exists())
                    .andExpect(jsonPath("$.password").exists());

            verify(amqpTemplate, never()).convertAndSend(anyString(), anyString(), any(EmailMessage.class));
        }
    }

    @Nested
    @DisplayName("User Login and Token Refresh")
    class LoginRefreshTests {

        private String loginUsername = "loginuser";
        private String loginPassword = "LoginPass123";
        private String loginEmail = "login@email.com";
        private String initialRefreshToken = "";

        @BeforeEach
        void setupLoginUser() throws Exception {
            userRepository.findByUsername(loginUsername).ifPresent(userRepository::delete);
            // Register a user for login tests
            RegisterRequest registerRequest = new RegisterRequest(loginUsername, loginEmail, loginPassword);
            mockMvc.perform(post("/api/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(registerRequest)))
                    .andExpect(status().isCreated());

            // Login to get initial tokens
            LoginRequest loginRequest = new LoginRequest(loginUsername, loginPassword);
            MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(loginRequest)))
                    .andExpect(status().isOk())
                    .andReturn();
            JwtResponse jwtResponse = objectMapper.readValue(loginResult.getResponse().getContentAsString(), JwtResponse.class);
            initialRefreshToken = jwtResponse.getRefreshToken();

            reset(amqpTemplate); // Reset spy after setup
        }

        @Test
        @DisplayName("AUTH-LOGIN-005: Should login successfully and return JWT tokens")
        void testLoginSuccess() throws Exception {
            LoginRequest request = new LoginRequest(loginUsername, loginPassword);

            MvcResult result = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").exists())
                    .andExpect(jsonPath("$.refreshToken").exists())
                    .andReturn();

            JwtResponse response = objectMapper.readValue(result.getResponse().getContentAsString(), JwtResponse.class);
            assertNotNull(response.getAccessToken());
            assertNotNull(response.getRefreshToken());
        }

        @Test
        @DisplayName("AUTH-LOGIN-006: Should fail login with incorrect password")
        void testLoginFailedIncorrectPassword() throws Exception {
            LoginRequest request = new LoginRequest(loginUsername, "wrongpassword");

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Unauthorized"));
        }

        @Test
        @DisplayName("AUTH-LOGIN-007: Should fail login with non-existent username")
        void testLoginFailedNonExistentUsername() throws Exception {
            LoginRequest request = new LoginRequest("nonexistent", "anypassword");

            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Unauthorized"));
        }

        @Test
        @DisplayName("AUTH-LOGIN-008: Should refresh access token successfully with valid refresh token")
        void testRefreshTokenSuccess() throws Exception {
            RefreshTokenRequest request = new RefreshTokenRequest(initialRefreshToken);

            MvcResult result = mockMvc.perform(post("/api/auth/refresh-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").exists())
                    .andExpect(jsonPath("$.refreshToken").value(initialRefreshToken))
                    .andReturn();

            JwtResponse response = objectMapper.readValue(result.getResponse().getContentAsString(), JwtResponse.class);
            assertNotNull(response.getAccessToken());
            assertNotEquals(response.getAccessToken(), initialRefreshToken);
        }

        @Test
        @DisplayName("AUTH-LOGIN-009: Should fail to refresh token with invalid refresh token")
        void testRefreshTokenFailedInvalidToken() throws Exception {
            RefreshTokenRequest request = new RefreshTokenRequest("invalid.jwt.token");

            mockMvc.perform(post("/api/auth/refresh-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid or expired refresh token"));
        }
    }
}
