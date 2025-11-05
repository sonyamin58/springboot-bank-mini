package com.sonyamin58.bankmini.api.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponse {
    private String type;
    private String info;
    private BigDecimal amount;
    private String description;
    private LocalDateTime transactionDate;
    private String referenceNumber;
}
