package com.banking.models.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class LimitUpdateRequest {

    @NotBlank(message = "Số tài khoản không được để trống")
    private String accountNumber;

    @NotNull(message = "Hạn mức ngày không được để trống")
    @DecimalMin(value = "0.00", message = "Hạn mức ngày không được là số âm")
    private BigDecimal dailyLimit;
}
