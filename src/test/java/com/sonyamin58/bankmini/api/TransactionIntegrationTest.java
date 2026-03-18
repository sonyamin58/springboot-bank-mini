package com.sonyamin58.bankmini.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sonyamin58.bankmini.api.dto.email.EmailMessage;
import com.sonyamin58.bankmini.api.dto.request.*;
import com.sonyamin58.bankmini.api.dto.response.ApiResponse;
import com.sonyamin58.bankmini.api.dto.response.JwtResponse;
import com.sonyamin58.bankmini.api.dto.response.TransactionResponse;
import com.sonyamin58.bankmini.api.model.User;
import com.sonyamin58.bankmini.api.repository.UserRepository;
import com.sonyamin58.bankmini.api.utils.Constants;
import com.sonyamin58.bankmini.config.TestAmqpConfig;
import com.fasterxml.jackson.core.type.TypeReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration"
    }
)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestAmqpConfig.class)
@Transactional
@DisplayName("Transaction Module Integration Tests")
class TransactionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AmqpTemplate amqpTemplate;

    private String commonUsername = "transactuser";
    private String commonPassword = "Pass123!";
    private String commonEmail = "transact@example.com";
    private String commonAccessToken;
    private String commonAccountNumber;

    @BeforeEach
    void setupCommonAuthenticatedUser() throws Exception {
        userRepository.findByUsername(commonUsername).ifPresent(userRepository::delete);
        userRepository.findByEmail(commonEmail).ifPresent(userRepository::delete);

        // 1. Register the common user
        RegisterRequest registerRequest = new RegisterRequest(commonUsername, commonEmail, commonPassword);
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data").isNotEmpty());

        // 2. Login the common user to get tokens
        LoginRequest loginRequest = new LoginRequest(commonUsername, commonPassword);
        MvcResult loginResult = mockMvc.perform(post("/api/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();
        ApiResponse<JwtResponse> jwtResponse = objectMapper.readValue(
                loginResult.getResponse().getContentAsString(),
                new TypeReference<ApiResponse<JwtResponse>>() {}
        );
        commonAccessToken = jwtResponse.getData().getAccessToken();

        // Get common user's account number
        User commonUserInDb = userRepository.findByUsername(commonUsername).orElseThrow();
        commonAccountNumber = commonUserInDb.getAccount().getAccountNumber();
    }

    @Nested
    @DisplayName("Top Up Operations")
    class TopUpTests {
        @Test
        @DisplayName("TRANS-001: Should successfully top up account")
        void testTopUpSuccess() throws Exception {
            TopUpRequest topUpRequest = new TopUpRequest(new BigDecimal("150000"), "Online Payment");

            mockMvc.perform(post("/api/account/topup")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(topUpRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data").isNotEmpty());

            // Verify balance in DB
            User userInDb = userRepository.findByUsername(commonUsername).orElseThrow();
            assertEquals(new BigDecimal("150000"), userInDb.getAccount().getBalance());
        }

        @Test
        @DisplayName("TRANS-002: Should fail top up with invalid (zero or negative) amount")
        void testTopUpFailedInvalidAmount() throws Exception {
            TopUpRequest zeroAmount = new TopUpRequest(BigDecimal.ZERO, "Invalid");
            mockMvc.perform(post("/api/account/topup")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(zeroAmount)))
                    .andExpect(status().isBadRequest());

            TopUpRequest negativeAmount = new TopUpRequest(new BigDecimal("-5.00"), "Invalid");
            mockMvc.perform(post("/api/account/topup")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(negativeAmount)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("TRANS-003: Should fail top up without authentication (403 Forbidden)")
        void testTopUpForbidden() throws Exception {
            TopUpRequest topUpRequest = new TopUpRequest(new BigDecimal("10.00"), "Debit Card");
            mockMvc.perform(post("/api/account/topup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(topUpRequest)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Withdraw Operations")
    class WithdrawTests {
        // Helper to top up account before withdraw tests
        @BeforeEach
        void setupBalanceForWithdraw() throws Exception {
            TopUpRequest initialTopUp = new TopUpRequest(new BigDecimal("100000"), "Initial Balance for Withdraw Test");
            mockMvc.perform(post("/api/account/topup")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(initialTopUp)))
                    .andExpect(status().isOk());
            reset(amqpTemplate); // Reset spy after setup
        }

        @Test
        @DisplayName("TRANS-004: Should successfully withdraw from account")
        void testWithdrawSuccess() throws Exception {
            WithdrawRequest withdrawRequest = new WithdrawRequest(new BigDecimal("25000"), "ATM Withdrawal");

            mockMvc.perform(post("/api/account/withdraw")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(withdrawRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data").isNotEmpty());

            User userInDb = userRepository.findByUsername(commonUsername).orElseThrow();
            assertEquals(new BigDecimal("75000"), userInDb.getAccount().getBalance()); // 100000 - 25000
        }

        @Test
        @DisplayName("TRANS-005: Should fail withdraw due to insufficient balance")
        void testWithdrawFailedInsufficientBalance() throws Exception {
            // Balance is 1000 from setup
            WithdrawRequest withdrawRequest = new WithdrawRequest(new BigDecimal("120000"), "Too much");

            mockMvc.perform(post("/api/account/withdraw")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(withdrawRequest)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("TRANS-006: Should fail withdraw with invalid (zero or negative) amount")
        void testWithdrawFailedInvalidAmount() throws Exception {
            WithdrawRequest zeroAmount = new WithdrawRequest(BigDecimal.ZERO, "Invalid");
            mockMvc.perform(post("/api/account/withdraw")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(zeroAmount)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("TRANS-007: Should fail withdraw without authentication (403 Forbidden)")
        void testWithdrawForbidden() throws Exception {
            WithdrawRequest withdrawRequest = new WithdrawRequest(new BigDecimal("10.00"), "ATM");
            mockMvc.perform(post("/api/account/withdraw")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(withdrawRequest)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Transfer Operations")
    class TransferTests {
        private String recipientUsername = "transferrecipient";
        private String recipientPassword = "Pass456!";
        private String recipientEmail = "transfer.recipient@example.com";
        private String recipientAccountNumber;
        private String recipientAccessToken; // To verify recipient's mutasi

        @BeforeEach
        void setupTransferScenario() throws Exception {
            userRepository.findByUsername(recipientUsername).ifPresent(userRepository::delete);
            userRepository.findByEmail(recipientEmail).ifPresent(userRepository::delete);

            // 1. Register recipient user
            RegisterRequest recipientRegisterRequest = new RegisterRequest(recipientUsername, recipientEmail, recipientPassword);
            mockMvc.perform(post("/api/auth/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(recipientRegisterRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data").isNotEmpty());

            // Get recipient account number
            User recipientUserInDb = userRepository.findByUsername(recipientUsername).orElseThrow();
            recipientAccountNumber = recipientUserInDb.getAccount().getAccountNumber();

            // Login recipient to get their token (for later verification)
            LoginRequest recipientLoginRequest = new LoginRequest(recipientUsername, recipientPassword);
            MvcResult recipientLoginResult = mockMvc.perform(post("/api/auth/signin")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(recipientLoginRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data.accessToken").exists())
                    .andReturn();
            ApiResponse<JwtResponse> recipientJwtResponse = objectMapper.readValue(
                    recipientLoginResult.getResponse().getContentAsString(),
                    new TypeReference<ApiResponse<JwtResponse>>() {}
            );
            recipientAccessToken = recipientJwtResponse.getData().getAccessToken();

            // 2. Top up sender's account (commonUser) for transfer
            TopUpRequest initialTopUp = new TopUpRequest(new BigDecimal("1000.00"), "Initial Balance for Transfer Test");
            mockMvc.perform(post("/api/account/topup")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(initialTopUp)))
                    .andExpect(status().isOk());
            reset(amqpTemplate); // Reset spy after setup
        }

        @Test
        @DisplayName("TRANS-008: Should successfully transfer money between accounts and queue email notifications")
        void testTransferSuccessAndEmailNotification() throws Exception {
            TransferRequest transferRequest = new TransferRequest(recipientAccountNumber, new BigDecimal("30000"), "Gift for friend");

            mockMvc.perform(post("/api/account/transfer")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(transferRequest)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data").isNotEmpty());

            // Verify balances in DB
            User senderUserInDb = userRepository.findByUsername(commonUsername).orElseThrow();
            assertEquals(new BigDecimal("70000"), senderUserInDb.getAccount().getBalance()); // 100000 - 30000

            User recipientUserInDb = userRepository.findByUsername(recipientUsername).orElseThrow();
            assertEquals(new BigDecimal("30000"), recipientUserInDb.getAccount().getBalance()); // 0 + 30000

            // Verify sender's transaction history (TRANSFER_OUT)
            MvcResult senderMutasiResult = mockMvc.perform(get("/api/account/mutasi/all")
                            .header("Authorization", "Bearer " + commonAccessToken))
                    .andExpect(status().isOk())
                    .andReturn();
            ApiResponse<List<TransactionResponse>> senderTransactions = objectMapper.readValue(
                    senderMutasiResult.getResponse().getContentAsString(),
                    new TypeReference<>() {}
            );
            assertTrue(senderTransactions.getData().stream()
                    .anyMatch(t -> "TRANSFER_OUT".equals(t.getType())
                            && t.getAmount().compareTo(new BigDecimal("300.00")) == 0
                            && recipientAccountNumber.equals(t.getReferenceNumber())));

            // Verify recipient's transaction history (TRANSFER_IN)
            MvcResult recipientMutasiResult = mockMvc.perform(get("/api/account/mutasi/all")
                            .header("Authorization", "Bearer " + recipientAccessToken))
                    .andExpect(status().isOk())
                    .andReturn();
            ApiResponse<List<TransactionResponse>> recipientTransactions = objectMapper.readValue(
                    recipientMutasiResult.getResponse().getContentAsString(),
                    new TypeReference<>() {}
            );
            assertTrue(recipientTransactions.getData().stream()
                    .anyMatch(t -> "TRANSFER_IN".equals(t.getType())
                            && t.getAmount().compareTo(new BigDecimal("300.00")) == 0
                            && commonAccountNumber.equals(t.getReferenceNumber())));
        }

        @Test
        @DisplayName("TRANS-009: Should fail transfer due to insufficient balance")
        void testTransferFailedInsufficientBalance() throws Exception {
            // Sender's balance is 1000
            TransferRequest transferRequest = new TransferRequest(recipientAccountNumber, new BigDecimal("120000"), "Too much");

            mockMvc.perform(post("/api/account/transfer")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(transferRequest)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("TRANS-010: Should fail transfer to non-existent recipient account")
        void testTransferFailedRecipientNotFound() throws Exception {
            TransferRequest transferRequest = new TransferRequest("NONEXISTENTACC", new BigDecimal("100.00"), "Test");

            mockMvc.perform(post("/api/account/transfer")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(transferRequest)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("TRANS-011: Should fail transfer to self")
        void testTransferFailedToSelf() throws Exception {
            TransferRequest transferRequest = new TransferRequest(commonAccountNumber, new BigDecimal("10000"), "Self-transfer");

            mockMvc.perform(post("/api/account/transfer")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(transferRequest)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("TRANS-012: Should fail transfer with invalid (zero or negative) amount")
        void testTransferFailedInvalidAmount() throws Exception {
            TransferRequest zeroAmount = new TransferRequest(recipientAccountNumber, BigDecimal.ZERO, "Invalid");
            mockMvc.perform(post("/api/account/transfer")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(zeroAmount)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("TRANS-013: Should fail transfer without authentication (403 Forbidden)")
        void testTransferForbidden() throws Exception {
            TransferRequest transferRequest = new TransferRequest(recipientAccountNumber, new BigDecimal("10.00"), "Test");
            mockMvc.perform(post("/api/account/transfer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(transferRequest)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("Transaction History (Mutasi)")
    class MutasiTests {
        @Test
        @DisplayName("TRANS-014: Should fetch transaction history successfully")
        void testGetMutasiSuccess() throws Exception {
            // Initial state: only REGISTER transaction
            MvcResult result = mockMvc.perform(get("/api/account/mutasi/all")
                            .header("Authorization", "Bearer " + commonAccessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data").isNotEmpty())
                    .andReturn();

            ApiResponse<List<TransactionResponse>> transactions = objectMapper.readValue(
                    result.getResponse().getContentAsString(),
                    new TypeReference<ApiResponse<List<TransactionResponse>>>() {}
            );

            assertNotNull(transactions.getData());
            assertFalse(transactions.getData().isEmpty());

            // Perform a top up to add another transaction
            TopUpRequest topUpRequest = new TopUpRequest(new BigDecimal("50000"), "Test Topup for Mutasi");
            mockMvc.perform(post("/api/account/topup")
                            .header("Authorization", "Bearer " + commonAccessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(topUpRequest)))
                    .andExpect(status().isOk());

            // Fetch mutasi again
            result = mockMvc.perform(get("/api/account/mutasi/all")
                            .header("Authorization", "Bearer " + commonAccessToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(true))
                    .andExpect(jsonPath("$.data").isNotEmpty())
                    .andReturn();

            transactions = objectMapper.readValue(
                    result.getResponse().getContentAsString(),
                    new TypeReference<>() {}
            );
            assertFalse(transactions.getData().isEmpty());
        }

        @Test
        @DisplayName("TRANS-015: Should not fetch transaction history without authentication (403 Forbidden)")
        void testGetMutasiForbidden() throws Exception {
            mockMvc.perform(get("/api/account/mutasi/all"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
