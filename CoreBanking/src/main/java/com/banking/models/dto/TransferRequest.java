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
public class TransferRequest {

    @NotBlank(message = "Số tài khoản nguồn không được để trống")
    private String sourceAccountNumber;

    @NotBlank(message = "Số tài khoản đích không được để trống")
    private String destinationAccountNumber;

    @NotNull(message = "Số tiền chuyển không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền chuyển phải lớn hơn 0")
    private BigDecimal amount;

    private String description;
}
