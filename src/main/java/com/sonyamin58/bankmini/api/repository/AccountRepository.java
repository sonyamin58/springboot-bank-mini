package com.sonyamin58.bankmini.api.repository;

import com.sonyamin58.bankmini.api.model.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByAccountNumber(String accountNumber);
    Optional<Account> findByUserId(UUID userId);
}