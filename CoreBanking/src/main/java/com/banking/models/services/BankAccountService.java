package com.banking.models.services;

import com.banking.exceptions.BusinessException;
import com.banking.exceptions.LimitExceededException;
import com.banking.models.dto.LimitUpdateRequest;
import com.banking.models.dto.TransferRequest;
import com.banking.models.entities.BankAccount;
import com.banking.models.entities.TransactionHistory;
import com.banking.models.repositories.BankAccountRepository;
import com.banking.models.repositories.TransactionHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BankAccountService {

    private final BankAccountRepository bankAccountRepository;
    private final TransactionHistoryRepository transactionHistoryRepository;

    @Transactional
    public void transfer(TransferRequest request, String customerEmail) {
        // 1. Fetch and validate source account
        BankAccount sourceAccount = bankAccountRepository.findByAccountNumber(request.getSourceAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Không tìm thấy tài khoản nguồn"));

        // Verify source account ownership
        if (!sourceAccount.getCustomer().getEmail().equalsIgnoreCase(customerEmail)) {
            throw new BusinessException(403, "Bạn không có quyền sử dụng tài khoản này");
        }

        // Verify source account is active
        if (sourceAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản nguồn đang bị khóa hoặc đóng");
        }

        // 2. Fetch and validate destination account
        BankAccount destinationAccount = bankAccountRepository.findByAccountNumber(request.getDestinationAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Không tìm thấy tài khoản đích"));

        // Verify destination account is active
        if (destinationAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản đích đang bị khóa hoặc đóng");
        }

        // Verify source and destination are not the same
        if (sourceAccount.getAccountNumber().equals(destinationAccount.getAccountNumber())) {
            throw new BusinessException(400, "Tài khoản nguồn và tài khoản đích không được trùng nhau");
        }

        // 3. Verify balance
        BigDecimal amount = request.getAmount();
        if (sourceAccount.getBalance().compareTo(amount) < 0) {
            throw new BusinessException(400, "Số dư tài khoản không đủ để thực hiện giao dịch");
        }

        // 4. Calculate aggregated sum of transfers for today
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = LocalDate.now().atTime(23, 59, 59, 999999999);

        BigDecimal currentDaySum = transactionHistoryRepository
                .sumAmountBySourceAccountAndCreatedAtBetween(sourceAccount, startOfDay, endOfDay);

        // 5. Enforce Daily Limit check
        if (currentDaySum.add(amount).compareTo(sourceAccount.getDailyLimit()) > 0) {
            throw new LimitExceededException("Quý khách đã vượt hạn mức giao dịch trong ngày");
        }

        // 6. Perform the transfer (update balances)
        sourceAccount.setBalance(sourceAccount.getBalance().subtract(amount));
        destinationAccount.setBalance(destinationAccount.getBalance().add(amount));

        bankAccountRepository.save(sourceAccount);
        bankAccountRepository.save(destinationAccount);

        // 7. Write transaction log
        TransactionHistory log = TransactionHistory.builder()
                .sourceAccount(sourceAccount)
                .destinationAccountNumber(destinationAccount.getAccountNumber())
                .amount(amount)
                .description(request.getDescription())
                .build();
        transactionHistoryRepository.save(log);
    }

    @Transactional
    public void updateDailyLimit(LimitUpdateRequest request, String customerEmail) {
        // Fetch and validate account
        BankAccount account = bankAccountRepository.findByAccountNumber(request.getAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Không tìm thấy tài khoản"));

        // Verify account ownership
        if (!account.getCustomer().getEmail().equalsIgnoreCase(customerEmail)) {
            throw new BusinessException(403, "Bạn không có quyền thay đổi hạn mức của tài khoản này");
        }

        // Update daily limit
        account.setDailyLimit(request.getDailyLimit());
        bankAccountRepository.save(account);
    }
}
