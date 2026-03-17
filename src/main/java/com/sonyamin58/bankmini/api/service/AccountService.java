package com.sonyamin58.bankmini.api.service;

import com.sonyamin58.bankmini.api.dto.request.TopUpRequest;
import com.sonyamin58.bankmini.api.dto.request.TransferRequest;
import com.sonyamin58.bankmini.api.dto.request.WithdrawRequest;
import com.sonyamin58.bankmini.api.dto.response.AccountResponse;
import com.sonyamin58.bankmini.api.exception.AccountNotFoundException;
import com.sonyamin58.bankmini.api.exception.InsufficientBalanceException;
import com.sonyamin58.bankmini.api.exception.InvalidAmountException;
import com.sonyamin58.bankmini.api.model.Account;
import com.sonyamin58.bankmini.api.model.Transaction;
import com.sonyamin58.bankmini.api.model.User;
import com.sonyamin58.bankmini.api.repository.AccountRepository;
import com.sonyamin58.bankmini.api.repository.TransactionRepository;
import com.sonyamin58.bankmini.api.repository.UserRepository;
import com.sonyamin58.bankmini.api.service.pubsub.EmailProducerService;
import jakarta.transaction.Transactional;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AccountService {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final EmailProducerService emailProducerService;
    private final CacheManager cacheManager;
    private static final Logger LOGGER = LoggerFactory.getLogger(AccountService.class);

    public AccountService(AccountRepository accountRepository, TransactionRepository transactionRepository, UserRepository userRepository, EmailProducerService emailProducerService, CacheManager cacheManager) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.emailProducerService = emailProducerService;
        this.cacheManager = cacheManager;
    }

    // Helper method to get user ID from username (from authenticated principal)
    public UUID getUserIdFromUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("User not found for username: " + username));
        return user.getId();
    }

    public String getAccountNumber(String username) throws AccountNotFoundException {
        UUID userId = getUserIdFromUsername(username);
        Account account = accountRepository.findByUserId(userId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found for user: " + username));

        return account.getAccountNumber();
    }

    @Cacheable(value = "account-detail", key = "#accountNumber")
    public AccountResponse getAccountDetail(String accountNumber) throws AccountNotFoundException {
        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Account not found for account: " + accountNumber));

        return new AccountResponse(
                account.getAccountNumber(),
                account.getBalance(),
                account.getCurrency(),
                account.getCreatedAt()
        );
    }

    @Transactional
    @CacheEvict(value = "account-detail", key = "#accountNumber")
    public void topup(String accountNumber, TopUpRequest topUpRequest) {
        try {
        // Defense in depth: null check (should be caught by @NotNull validation)
        if (topUpRequest.getAmount() == null) {
            throw new InvalidAmountException("Top-up amount is required.");
        }
        
        if (topUpRequest.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Top-up amount must be positive.");
        }

        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Account not found for account: " + accountNumber));

        account.setBalance(account.getBalance().add(topUpRequest.getAmount()));
        account.setUpdatedAt(LocalDateTime.now());
        accountRepository.save(account);

        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setAmount(topUpRequest.getAmount());
        transaction.setType(Transaction.TransactionType.CREDIT);
        transaction.setInfo(Transaction.TransactionInfo.TOP_UP);
        transaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        transaction.setDescription("Top-up via " + topUpRequest.getMethod());
        transaction.setTransactionDate(LocalDateTime.now());
        transactionRepository.save(transaction);

        User user = account.getUser();
        // TODO: Optionally send email for top-up
        runAfterCommit(() -> emailProducerService.sendTopUpNotification(
                user.getEmail(),
                user.getUsername(),
                topUpRequest.getAmount().toPlainString()
        ));
        } catch (Exception ex) {
            LOGGER.error("Topup failed for accountNumber={}", accountNumber, ex);
            throw ex instanceof RuntimeException ? (RuntimeException) ex : new RuntimeException(ex);
        }

        // Clear cache for both accounts after successful transfer
        evictAccountCache(accountNumber);
    }

    @Transactional
    @CacheEvict(value = "account-detail", key = "#accountNumber")
    public void withdraw(String accountNumber, WithdrawRequest withdrawRequest) {
        try {
        // Defense in depth: null check (should be caught by @NotNull validation)
        if (withdrawRequest.getAmount() == null) {
            throw new InvalidAmountException("Withdraw amount is required.");
        }
        
        if (withdrawRequest.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Withdraw amount must be positive.");
        }

        Account account = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Account not found for account: " + accountNumber));

        if (account.getBalance().compareTo(withdrawRequest.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance.");
        }

        account.setBalance(account.getBalance().subtract(withdrawRequest.getAmount()));
        accountRepository.save(account);

        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setAmount(withdrawRequest.getAmount());
        transaction.setType(Transaction.TransactionType.DEBIT);
        transaction.setInfo(Transaction.TransactionInfo.WITHDRAW);
        transaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        transaction.setDescription("Withdraw to " + withdrawRequest.getMethod());
        transaction.setTransactionDate(LocalDateTime.now());
        transactionRepository.save(transaction);
        User user = account.getUser();
        runAfterCommit(() -> emailProducerService.sendWithdrawNotification(
                user.getEmail(),
                user.getUsername(),
                withdrawRequest.getAmount().toPlainString(),
                withdrawRequest.getMethod()
        ));
        } catch (Exception ex) {
            LOGGER.error("Withdraw failed for accountNumber={}", accountNumber, ex);
            throw ex instanceof RuntimeException ? (RuntimeException) ex : new RuntimeException(ex);
        }

        // Clear cache for both accounts after successful transfer
        evictAccountCache(accountNumber);
    }

    @Transactional
    public void transfer(String accountNumber, TransferRequest transferRequest) {
        try {
        // Defense in depth: null check (should be caught by @NotNull validation)
        if (transferRequest.getAmount() == null) {
            throw new InvalidAmountException("Transfer amount is required.");
        }
        
        if (transferRequest.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Transfer amount must be positive.");
        }

        Account sourceAccount = accountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException("Source account not found for account: " + accountNumber));

        if (sourceAccount.getAccountNumber().equals(transferRequest.getRecipientAccountNumber())) {
            throw new InvalidAmountException("Cannot transfer to your own account.");
        }

        Account recipientAccount = accountRepository.findByAccountNumber(transferRequest.getRecipientAccountNumber())
                .orElseThrow(() -> new AccountNotFoundException("Recipient account not found: " + transferRequest.getRecipientAccountNumber()));

        if (sourceAccount.getBalance().compareTo(transferRequest.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for transfer.");
        }

        // Debit source account
        sourceAccount.setBalance(sourceAccount.getBalance().subtract(transferRequest.getAmount()));
        accountRepository.save(sourceAccount);

        // Credit recipient account
        recipientAccount.setBalance(recipientAccount.getBalance().add(transferRequest.getAmount()));
        accountRepository.save(recipientAccount);

        // Record source transaction
        Transaction sourceTransaction = new Transaction();
        sourceTransaction.setAccount(sourceAccount);
        sourceTransaction.setAmount(transferRequest.getAmount());
        sourceTransaction.setType(Transaction.TransactionType.DEBIT);
        sourceTransaction.setInfo(Transaction.TransactionInfo.TRANSFER_OUT);
        sourceTransaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        sourceTransaction.setDescription("Transfer to " + transferRequest.getRecipientAccountNumber() + (transferRequest.getNotes() != null ? " - " + transferRequest.getNotes() : ""));
        sourceTransaction.setTransactionDate(LocalDateTime.now());
        sourceTransaction.setReferenceNumber(recipientAccount.getAccountNumber());
        transactionRepository.save(sourceTransaction);

        // Record recipient transaction
        Transaction recipientTransaction = new Transaction();
        recipientTransaction.setAccount(recipientAccount);
        recipientTransaction.setAmount(transferRequest.getAmount());
        recipientTransaction.setType(Transaction.TransactionType.CREDIT);
        recipientTransaction.setInfo(Transaction.TransactionInfo.TRANSFER_IN);
        recipientTransaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        recipientTransaction.setDescription("Transfer from " + sourceAccount.getAccountNumber() + (transferRequest.getNotes() != null ? " - " + transferRequest.getNotes() : ""));
        recipientTransaction.setTransactionDate(LocalDateTime.now());
        recipientTransaction.setSourceNumber(sourceAccount.getAccountNumber());
        transactionRepository.save(recipientTransaction);


        // TO DO send email
        User userSource = sourceAccount.getUser();
        User userReceipent = recipientAccount.getUser();

        runAfterCommit(() -> emailProducerService.sendTransferOutNotification(
                userSource.getEmail(),
                userSource.getUsername(),
                userReceipent.getUsername(),
                transferRequest.getAmount().toPlainString(),
                recipientAccount.getAccountNumber()
        ));


        runAfterCommit(() -> emailProducerService.sendTransferInNotification(
                userReceipent.getEmail(),
                userReceipent.getUsername(),
                userSource.getUsername(),
                transferRequest.getAmount().toPlainString(),
                sourceAccount.getAccountNumber()
        ));
        } catch (Exception ex) {
            LOGGER.error("Transfer failed for accountNumber={} to recipient={} amount={}", accountNumber, transferRequest.getRecipientAccountNumber(), transferRequest.getAmount(), ex);
            throw ex instanceof RuntimeException ? (RuntimeException) ex : new RuntimeException(ex);
        }
        // Clear cache for both accounts after successful transfer
        evictAccountCache(accountNumber);
        evictAccountCache(transferRequest.getRecipientAccountNumber());
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private void evictAccountCache(String accountNumber) {
        try {
            if (cacheManager != null) {
                var cache = cacheManager.getCache("account-detail");
                if (cache != null) {
                    cache.evict(accountNumber);
                }
            }
        } catch (Exception ex) {
            LOGGER.warn("Failed to evict cache for accountNumber={}: {}", accountNumber, ex.getMessage());
        }
    }
}
