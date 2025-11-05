package com.sonyamin58.bankmini.api.repository;


import com.sonyamin58.bankmini.api.model.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TransactionRepository  extends JpaRepository<Transaction, UUID> {
    List<Transaction> findByAccountIdOrderByTransactionDateDesc(UUID accountId);
    Page<Transaction> findByAccountIdOrderByTransactionDateDesc(UUID accountId, Pageable pageable);
}