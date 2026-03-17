package com.sonyamin58.bankmini.api.controller;

import com.sonyamin58.bankmini.api.dto.request.TopUpRequest;
import com.sonyamin58.bankmini.api.dto.request.TransferRequest;
import com.sonyamin58.bankmini.api.dto.request.WithdrawRequest;
import com.sonyamin58.bankmini.api.dto.response.AccountResponse;
import com.sonyamin58.bankmini.api.dto.response.ApiResponse;
import com.sonyamin58.bankmini.api.dto.response.TransactionResponse;
import com.sonyamin58.bankmini.api.service.AccountService;
import com.sonyamin58.bankmini.api.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/account")
@SecurityRequirement(name = "Bearer Authentication") // For Swagger, indicates this API needs token
@Tag(name = "Account Management", description = "API for account operations (top-up, transfer, withdraw, mutasi)")
public class AccountController {

    private final AccountService accountService;
    private final TransactionService transactionService;
    private static final Logger LOGGER = LoggerFactory.getLogger(AccountController.class);
 
    public AccountController(AccountService accountService, TransactionService transactionService) {
        this.accountService = accountService;
        this.transactionService = transactionService;
    }

    @Operation(summary = "Get current user's account details")
    @GetMapping("/detail")
    public ResponseEntity<ApiResponse<AccountResponse>> getAccountDetails(@AuthenticationPrincipal UserDetails userDetails) {
        LOGGER.info("Account detail requested by username={}", userDetails.getUsername());
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());

        AccountResponse accountResponse = accountService.getAccountDetail(accountNumber);

        LOGGER.info("Account detail fetched for accountNumber={}", accountNumber);

        return new ResponseEntity<>(ApiResponse.success(accountResponse, "Success"), HttpStatus.OK);
    }

    @Operation(summary = "Top up account balance")
    @PostMapping("/topup")
    public ResponseEntity<ApiResponse<String>> topUp(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody TopUpRequest request) {
        LOGGER.info("Topup requested by username={}, amount={}, method={}", userDetails.getUsername(), request.getAmount(), request.getMethod());
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());

        accountService.topup(accountNumber, request);
        
        LOGGER.info("Topup completed for username={}", userDetails.getUsername());
        return new ResponseEntity<>(ApiResponse.success("Top-up successful", "Success"), HttpStatus.OK);
    }

    @Operation(summary = "Withdraw money from account")
    @PostMapping("/withdraw")
    public ResponseEntity<ApiResponse<String>> withdraw(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody WithdrawRequest request) {
        LOGGER.info("Withdraw requested by username={}, amount={}, method={}", userDetails.getUsername(), request.getAmount(), request.getMethod());
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());
        
        accountService.withdraw(accountNumber, request);
        
        LOGGER.info("Withdraw completed for username={}", userDetails.getUsername());
        return new ResponseEntity<>(ApiResponse.success("Withdraw successful", "Success"), HttpStatus.OK);
    }

    @Operation(summary = "Transfer money to another account")
    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<String>> transfer(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody TransferRequest request) {
        LOGGER.info("Transfer requested by username={}, to={}, amount={}, notes={}", userDetails.getUsername(), request.getRecipientAccountNumber(), request.getAmount(), request.getNotes());
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());
        
        accountService.transfer(accountNumber, request);
        
        LOGGER.info("Transfer completed by username={} to recipient={}", userDetails.getUsername(), request.getRecipientAccountNumber());
        return new ResponseEntity<>(ApiResponse.success("Transfer successful", "Success"), HttpStatus.OK);
    }

    @Operation(summary = "Get transaction history (mutasi) for the current account")
    @GetMapping("/mutasi/all")
    public ResponseEntity<ApiResponse<List<TransactionResponse>>> getMutasi(@AuthenticationPrincipal UserDetails userDetails) {
        LOGGER.info("Transaction history (all) requested by username={}", userDetails.getUsername());
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());

        List<TransactionResponse> mutasi = transactionService.getAllTransactions(accountNumber);

        LOGGER.info("Transaction history (all) fetched for accountNumber={}", accountNumber);
        return new ResponseEntity<>(ApiResponse.success(mutasi, "Success"), HttpStatus.OK);
    }

    @Operation(summary = "Get transaction history (mutasi) for the current account")
    @GetMapping("/mutasi/page")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMutasi(@AuthenticationPrincipal UserDetails userDetails, @RequestParam(defaultValue = "0") int page,
                                                               @RequestParam(defaultValue = "10") int size) {
        LOGGER.info("Transaction history (page) requested by username={}, page={}, size={}", userDetails.getUsername(), page, size);
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());

        Page<TransactionResponse> mutasi = transactionService.getPaginationTransactions(accountNumber, page, size);

        LOGGER.info("Transaction history (page) fetched for accountNumber={}, page={}, size={}", accountNumber, page, size);
        Map<String, Object> response = new HashMap<>();
        response.put("items", mutasi.getContent());
        Map<String, Object> meta = new HashMap<>();
        meta.put("page", mutasi.getNumber());
        meta.put("size", mutasi.getSize());
        meta.put("totalElements", mutasi.getTotalElements());
        meta.put("totalPages", mutasi.getTotalPages());
        response.put("meta", meta);

        return new ResponseEntity<>(ApiResponse.success(response, "Success"), HttpStatus.OK);
    }
}
