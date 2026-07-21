package com.banking.controllers;

import com.banking.advice.ApiResponse;
import com.banking.models.dto.LimitUpdateRequest;
import com.banking.models.dto.TransferRequest;
import com.banking.models.entities.BankAccount;
import com.banking.models.repositories.BankAccountRepository;
import com.banking.models.services.BankAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/bankAccounts")
@RequiredArgsConstructor
public class BankAccountController {

    private final BankAccountRepository bankAccountRepository;
    private final BankAccountService bankAccountService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BankAccount>>> getAllBankAccounts() {
        return ResponseEntity.ok(ApiResponse.success(bankAccountRepository.findAll(),
                "Fetched all bank accounts successfully"));
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<Void>> transfer(@Valid @RequestBody TransferRequest request, Principal principal) {
        bankAccountService.transfer(request, principal.getName());
        return ResponseEntity.ok(ApiResponse.success(null, "Chuyển khoản thành công"));
    }

    @PutMapping("/limit")
    public ResponseEntity<ApiResponse<Void>> updateLimit(@Valid @RequestBody LimitUpdateRequest request, Principal principal) {
        bankAccountService.updateDailyLimit(request, principal.getName());
        return ResponseEntity.ok(ApiResponse.success(null, "Cập nhật hạn mức ngày thành công"));
    }
}
