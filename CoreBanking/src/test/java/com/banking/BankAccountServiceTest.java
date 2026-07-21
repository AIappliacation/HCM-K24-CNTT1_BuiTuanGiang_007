package com.banking;

import com.banking.exceptions.BusinessException;
import com.banking.exceptions.LimitExceededException;
import com.banking.models.dto.LimitUpdateRequest;
import com.banking.models.dto.TransferRequest;
import com.banking.models.entities.BankAccount;
import com.banking.models.entities.Customer;
import com.banking.models.repositories.BankAccountRepository;
import com.banking.models.repositories.TransactionHistoryRepository;
import com.banking.models.services.BankAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BankAccountServiceTest {

    @Mock
    private BankAccountRepository bankAccountRepository;

    @Mock
    private TransactionHistoryRepository transactionHistoryRepository;

    @InjectMocks
    private BankAccountService bankAccountService;

    private Customer customer;
    private BankAccount sourceAccount;
    private BankAccount destinationAccount;

    @BeforeEach
    void setUp() {
        customer = Customer.builder()
                .id(1L)
                .email("test@example.com")
                .fullName("Test User")
                .build();

        sourceAccount = BankAccount.builder()
                .id(1L)
                .accountNumber("111111")
                .balance(new BigDecimal("100000000.0000"))
                .dailyLimit(new BigDecimal("50000000.0000"))
                .status(BankAccount.AccountStatus.ACTIVE)
                .customer(customer)
                .build();

        destinationAccount = BankAccount.builder()
                .id(2L)
                .accountNumber("222222")
                .balance(new BigDecimal("1000000.0000"))
                .status(BankAccount.AccountStatus.ACTIVE)
                .customer(Customer.builder().id(2L).email("other@example.com").build())
                .build();
    }

    @Test
    void testTransfer_Success() {
        TransferRequest request = TransferRequest.builder()
                .sourceAccountNumber("111111")
                .destinationAccountNumber("222222")
                .amount(new BigDecimal("10000000.0000"))
                .description("Transfer 10M")
                .build();

        when(bankAccountRepository.findByAccountNumber("111111")).thenReturn(Optional.of(sourceAccount));
        when(bankAccountRepository.findByAccountNumber("222222")).thenReturn(Optional.of(destinationAccount));
        when(transactionHistoryRepository.sumAmountBySourceAccountAndCreatedAtBetween(
                eq(sourceAccount), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(BigDecimal.ZERO);

        assertDoesNotThrow(() -> bankAccountService.transfer(request, "test@example.com"));

        assertEquals(new BigDecimal("90000000.0000"), sourceAccount.getBalance());
        assertEquals(new BigDecimal("11000000.0000"), destinationAccount.getBalance());

        verify(bankAccountRepository, times(1)).save(sourceAccount);
        verify(bankAccountRepository, times(1)).save(destinationAccount);
        verify(transactionHistoryRepository, times(1)).save(any());
    }

    @Test
    void testTransfer_ExceedDailyLimit_ThrowsLimitExceededException() {
        TransferRequest request = TransferRequest.builder()
                .sourceAccountNumber("111111")
                .destinationAccountNumber("222222")
                .amount(new BigDecimal("20000000.0000"))
                .description("Transfer 20M")
                .build();

        when(bankAccountRepository.findByAccountNumber("111111")).thenReturn(Optional.of(sourceAccount));
        when(bankAccountRepository.findByAccountNumber("222222")).thenReturn(Optional.of(destinationAccount));
        
        // Let's mock that the user already transferred 40M today
        when(transactionHistoryRepository.sumAmountBySourceAccountAndCreatedAtBetween(
                eq(sourceAccount), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("40000000.0000"));

        // 40M + 20M = 60M > 50M (daily limit) -> should throw LimitExceededException
        LimitExceededException exception = assertThrows(LimitExceededException.class, () -> {
            bankAccountService.transfer(request, "test@example.com");
        });

        assertEquals(429, exception.getCode());
        assertEquals("Quý khách đã vượt hạn mức giao dịch trong ngày", exception.getMessage());

        // Verify no changes saved
        verify(bankAccountRepository, never()).save(any());
        verify(transactionHistoryRepository, never()).save(any());
    }

    @Test
    void testUpdateDailyLimit_Success() {
        LimitUpdateRequest request = LimitUpdateRequest.builder()
                .accountNumber("111111")
                .dailyLimit(new BigDecimal("100000000.0000"))
                .build();

        when(bankAccountRepository.findByAccountNumber("111111")).thenReturn(Optional.of(sourceAccount));

        assertDoesNotThrow(() -> bankAccountService.updateDailyLimit(request, "test@example.com"));

        assertEquals(new BigDecimal("100000000.0000"), sourceAccount.getDailyLimit());
        verify(bankAccountRepository, times(1)).save(sourceAccount);
    }

    @Test
    void testUpdateDailyLimit_Forbidden_ThrowsBusinessException() {
        LimitUpdateRequest request = LimitUpdateRequest.builder()
                .accountNumber("111111")
                .dailyLimit(new BigDecimal("100000000.0000"))
                .build();

        when(bankAccountRepository.findByAccountNumber("111111")).thenReturn(Optional.of(sourceAccount));

        // Attempting to update using wrong customer email
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            bankAccountService.updateDailyLimit(request, "hacker@example.com");
        });

        assertEquals(403, exception.getCode());
        verify(bankAccountRepository, never()).save(any());
    }
}
