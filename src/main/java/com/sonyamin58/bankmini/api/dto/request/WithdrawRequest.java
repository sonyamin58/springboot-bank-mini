package com.sonyamin58.bankmini.api.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WithdrawRequest {
    @NotNull(message = "Amount is required")
    @DecimalMin(value = "50000", inclusive = true, message = "Amount must be at least 50000")
    private BigDecimal amount;

    @NotBlank(message = "Method is required")
    private String method; // e.g., "ATM", "Bank Counter"
}
