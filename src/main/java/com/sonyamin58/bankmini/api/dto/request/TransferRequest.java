package com.sonyamin58.bankmini.api.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TransferRequest {
    @NotBlank
    private String recipientAccountNumber;

    @DecimalMin(value = "0.01", inclusive = true)
    private BigDecimal amount;

    private String notes;

    public TransferRequest(String recipientAccountNumber, BigDecimal amount, String notes) {}
}
