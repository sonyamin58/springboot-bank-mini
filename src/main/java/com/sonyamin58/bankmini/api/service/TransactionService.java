package com.sonyamin58.bankmini.api.service;

import com.sonyamin58.bankmini.api.dto.response.TransactionResponse;
import com.sonyamin58.bankmini.api.exception.AccountNotFoundException;
import com.sonyamin58.bankmini.api.model.Account;
import com.sonyamin58.bankmini.api.model.Transaction;
import com.sonyamin58.bankmini.api.repository.AccountRepository;
import com.sonyamin58.bankmini.api.repository.TransactionRepository;
import com.sonyamin58.bankmini.api.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class TransactionService {
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    public TransactionService(TransactionRepository transactionRepository, AccountRepository accountRepository, UserRepository userRepository) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
    }

    public List<TransactionResponse> getAllTransactions(String accountNumber) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Account not found for account: " + accountNumber));

        List<Transaction> transactions = transactionRepository.findByAccountIdOrderByTransactionDateDesc(account.getId());

        return transactions.stream()
                .map(this::convertToDto)
                .collect(Collectors.toList());
    }

    public Page<TransactionResponse> getPaginationTransactions(String accountNumber, int page, int size) {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Account not found for account: " + accountNumber));

        Pageable pageable = PageRequest.of(page, size);
        Page<Transaction> transactionsPage = transactionRepository.findByAccountIdOrderByTransactionDateDesc(account.getId(), pageable);

        return transactionsPage.map(this::convertToDto);
    }

    private TransactionResponse convertToDto(Transaction transaction) {
        return new TransactionResponse(
                transaction.getType().name(),
                transaction.getInfo().name(),
                transaction.getAmount(),
                transaction.getDescription(),
                transaction.getTransactionDate(),
                transaction.getReferenceNumber()
        );
    }
}
