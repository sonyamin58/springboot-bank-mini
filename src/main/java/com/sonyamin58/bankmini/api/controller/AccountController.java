package com.sonyamin58.bankmini.api.controller;

import com.sonyamin58.bankmini.api.dto.request.TopUpRequest;
import com.sonyamin58.bankmini.api.dto.request.TransferRequest;
import com.sonyamin58.bankmini.api.dto.request.WithdrawRequest;
import com.sonyamin58.bankmini.api.dto.response.AccountResponse;
import com.sonyamin58.bankmini.api.dto.response.TransactionResponse;
import com.sonyamin58.bankmini.api.service.AccountService;
import com.sonyamin58.bankmini.api.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/account")
@SecurityRequirement(name = "Bearer Authentication") // For Swagger, indicates this API needs token
@Tag(name = "Account Management", description = "API for account operations (top-up, transfer, withdraw, mutasi)")
public class AccountController {

    private final AccountService accountService;
    private final TransactionService transactionService;

    public AccountController(AccountService accountService, TransactionService transactionService) {
        this.accountService = accountService;
        this.transactionService = transactionService;
    }

    @Operation(summary = "Get current user's account details")
    @GetMapping("/detail")
    public ResponseEntity<AccountResponse> getAccountDetails(@AuthenticationPrincipal UserDetails userDetails) {
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());

        AccountResponse accountResponse = accountService.getAccountDetail(accountNumber);

        return new ResponseEntity<>(accountResponse, HttpStatus.OK);
    }

    @Operation(summary = "Top up account balance")
    @PostMapping("/topup")
    public ResponseEntity<String> topUp(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody TopUpRequest request) {
        accountService.topup(userDetails.getUsername(), request);
        return new ResponseEntity<>("Top-up successful", HttpStatus.OK);
    }

    @Operation(summary = "Withdraw money from account")
    @PostMapping("/withdraw")
    public ResponseEntity<String> withdraw(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody WithdrawRequest request) {
        accountService.withdraw(userDetails.getUsername(), request);
        return new ResponseEntity<>("Withdraw successful", HttpStatus.OK);
    }

    @Operation(summary = "Transfer money to another account")
    @PostMapping("/transfer")
    public ResponseEntity<String> transfer(@AuthenticationPrincipal UserDetails userDetails, @Valid @RequestBody TransferRequest request) {
        accountService.transfer(userDetails.getUsername(), request);
        return new ResponseEntity<>("Transfer successful", HttpStatus.OK);
    }

    @Operation(summary = "Get transaction history (mutasi) for the current account")
    @GetMapping("/mutasi/all")
    public ResponseEntity<List<TransactionResponse>> getMutasi(@AuthenticationPrincipal UserDetails userDetails) {
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());

        List<TransactionResponse> mutasi = transactionService.getAllTransactions(accountNumber);

        return new ResponseEntity<>(mutasi, HttpStatus.OK);
    }

    @Operation(summary = "Get transaction history (mutasi) for the current account")
    @GetMapping("/mutasi/page")
    public ResponseEntity<Page<TransactionResponse>> getMutasi(@AuthenticationPrincipal UserDetails userDetails, @RequestParam(defaultValue = "0") int page,
                                                               @RequestParam(defaultValue = "10") int size) {
        String accountNumber = accountService.getAccountNumber(userDetails.getUsername());

        Pageable pageable = PageRequest.of(page, size, Sort.by("transactionDate").descending());

        Page<TransactionResponse> mutasi = transactionService.getPaginationTransactions(accountNumber, page, size);

        return new ResponseEntity<>(mutasi, HttpStatus.OK);
    }
}
