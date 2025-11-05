package com.sonyamin58.bankmini.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transactions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "trx_id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "account_id", referencedColumnName = "account_id", nullable = false)
    private Account account; // Account where the transaction occurred (source or destination)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionInfo info;

    @Column(nullable = false)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(nullable = true)
    private String description;

    @Column(nullable = false)
    private LocalDateTime transactionDate;

    @Column(nullable = true)
    private String referenceNumber; // For transfer, the other account number

    @Column(nullable = true)
    private String sourceNumber; // For transfer, the other account number

    public enum TransactionInfo {
        TOP_UP, WITHDRAW, TRANSFER_IN, TRANSFER_OUT, REGISTER
    }

    public enum TransactionStatus {
        SUCCESS, FAILURE, PENDING
    }

    public  enum TransactionType {
        CREDIT, DEBIT
    }
}
