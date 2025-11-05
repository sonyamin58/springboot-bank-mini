package com.sonyamin58.bankmini.api.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class WithdrawRequest {
    @DecimalMin(value = "0.01", inclusive = true)
    private BigDecimal amount;

    @NotBlank
    private String method; // e.g., "ATM", "Bank Counter"

    public WithdrawRequest(BigDecimal amount, String method) {}
}
