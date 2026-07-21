# LỊCH SỬ CÁC CÂU PROMPT ĐIỀU HƯỚNG AI (ITERATIVE PROMPTING HISTORY)
## Môn học: AI-Assisted System Design
## Sinh viên thực hiện: Bùi Tuấn Giang
## Chủ đề: Phân hệ Kiểm soát Hạn mức Chuyển tiền Core Banking

---

### --- PROMPT 1: THIẾT KẾ CẤU TRÚC LƯU TRỮ HẠN MỨC VÀ TRANSACTIONHISTORY ---

**[USER PROMPT]**:
> Chào bạn, tôi đang làm việc trên dự án Core Banking viết bằng Spring Boot + Hibernate/JPA. 
> Yêu cầu nghiệp vụ mới từ bộ phận Quản trị Rủi ro như sau:
> 1. Mỗi tài khoản ngân hàng (`BankAccount`) cần có thêm hạn mức chuyển tiền ngày (`Daily Limit`), mặc định là 50,000,000 VND.
> 2. Hệ thống phải ghi nhận lịch sử các giao dịch chuyển tiền thành công (`TransactionHistory`) để làm căn cứ tính tổng tiền đã chuyển trong ngày hiện tại. Hãy thiết kế thực thể này và gán cấu trúc chỉ mục (indexing) phù hợp để câu lệnh tính tổng tiền chạy cực nhanh dưới cơ sở dữ liệu.
> 
> Hãy cho tôi biết cần thêm gì vào `BankAccount` và viết hoàn chỉnh code lớp thực thể `TransactionHistory.java`.

**[AI RESPONSE]**:
Chào bạn, để đáp ứng yêu cầu nghiệp vụ về hạn mức ngày và tối ưu hóa việc tính toán tổng số tiền đã chuyển, chúng ta sẽ thực hiện 2 thay đổi như sau:

1. **Bổ sung trường vào `BankAccount.java`**:
   Thêm thuộc tính `dailyLimit` kiểu `BigDecimal` với giá trị mặc định là 50,000,000 VND:
   ```java
   @Column(name = "daily_limit", nullable = false, precision = 19, scale = 4)
   @Builder.Default
   private BigDecimal dailyLimit = new BigDecimal("50000000.0000");
   ```

2. **Tạo thực thể `TransactionHistory.java` với Index tối ưu**:
   Để tối ưu hóa câu lệnh `SUM()` lọc theo tài khoản chuyển đi (`sourceAccount`) và ngày giao dịch (`createdAt`), chúng ta sẽ định nghĩa một **Compound Index** tên là `idx_source_account_created_at` trên hai cột này.

Dưới đây là mã nguồn chi tiết của file `TransactionHistory.java`:
```java
package com.banking.models.entities;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "transaction_histories",
    indexes = {
        @Index(name = "idx_source_account_created_at", columnList = "source_account_id, created_at")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransactionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Tài khoản nguồn thực hiện chuyển tiền
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id", nullable = false)
    private BankAccount sourceAccount;

    // Số tài khoản nhận tiền (có thể nội bộ hoặc liên ngân hàng)
    @Column(name = "destination_account_number", nullable = false, length = 50)
    private String destinationAccountNumber;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
```

---

### --- PROMPT 2: VIẾT TRUY VẤN JPQL TÍNH TỔNG TIỀN GIAO DỊCH TỐI ƯU ---

**[USER PROMPT]**:
> Cảm ơn bạn. Thiết kế chỉ mục trên `(source_account_id, created_at)` rất chính xác.
> Bây giờ hãy viết repository `TransactionHistoryRepository.java` kế thừa `JpaRepository`.
> Tôi cần một câu lệnh JPQL sử dụng `@Query` để tính tổng số tiền một tài khoản nguồn đã chuyển trong một ngày cụ thể (từ `startOfDay` đến `endOfDay`). Hãy nhớ sử dụng hàm `COALESCE` của SQL để nếu chưa có giao dịch nào thì trả về `0` thay vì `null`.

**[AI RESPONSE]**:
Chào bạn, dưới đây là mã nguồn chi tiết cho interface `TransactionHistoryRepository.java` chứa câu truy vấn JPQL tính tổng số tiền tối ưu:

```java
package com.banking.models.repositories;

import com.banking.models.entities.BankAccount;
import com.banking.models.entities.TransactionHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface TransactionHistoryRepository extends JpaRepository<TransactionHistory, Long> {

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM TransactionHistory t " +
           "WHERE t.sourceAccount = :sourceAccount " +
           "AND t.createdAt >= :startOfDay " +
           "AND t.createdAt <= :endOfDay")
    BigDecimal sumAmountBySourceAccountAndCreatedAtBetween(
            @Param("sourceAccount") BankAccount sourceAccount,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("endOfDay") LocalDateTime endOfDay
    );
}
```

---

### --- PROMPT 3: LẬP TRÌNH CORE LOGIC SERVICE CHUYỂN KHOẢN VÀ CHECK HẠN MỨC ---

**[USER PROMPT]**:
> Hãy viết lớp nghiệp vụ `BankAccountService.java` để xử lý các logic sau:
> 1. Phương thức `transfer(TransferRequest request, String customerEmail)`:
>    - Tìm kiếm tài khoản nguồn và tài khoản đích bằng phương thức tối ưu (hãy thêm `findByAccountNumber` vào `BankAccountRepository` thay vì dùng `findAll()`).
>    - Xác thực: Tài khoản nguồn phải thuộc về khách hàng đang đăng nhập (`customerEmail`). Cả hai tài khoản phải có trạng thái là `ACTIVE`.
>    - Kiểm tra số dư tài khoản nguồn có đủ chuyển khoản không.
>    - Tính tổng số tiền đã chuyển khoản hôm nay (từ `00:00:00` đến `23:59:59.999` của ngày hôm nay) bằng query JPQL đã viết ở repository.
>    - Nếu `tổng_đã_chuyển + số_tiền_chuyển_mới > dailyLimit`, ném ra ngoại lệ `LimitExceededException` với thông báo `"Quý khách đã vượt hạn mức giao dịch trong ngày"`.
>    - Cập nhật số dư hai tài khoản, lưu lại và ghi nhận lịch sử vào bảng `TransactionHistory`. Phương thức phải được đánh dấu `@Transactional`.
> 2. Phương thức `updateDailyLimit(LimitUpdateRequest request, String customerEmail)`:
>    - Cho phép khách hàng tự cập nhật tăng/giảm hạn mức ngày của chính tài khoản mình sở hữu.

**[AI RESPONSE]**:
Chào bạn, trước hết chúng ta bổ sung phương thức truy vấn tối ưu vào `BankAccountRepository.java`:
```java
public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {
    Optional<BankAccount> findByAccountNumber(String accountNumber);
}
```

Dưới đây là mã nguồn hoàn chỉnh của `BankAccountService.java` xử lý toàn bộ logic nghiệp vụ, chạy dưới cơ chế Transactional để đảm bảo tính nguyên tử (ACID):

```java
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

@Service
@RequiredArgsConstructor
public class BankAccountService {

    private final BankAccountRepository bankAccountRepository;
    private final TransactionHistoryRepository transactionHistoryRepository;

    @Transactional
    public void transfer(TransferRequest request, String customerEmail) {
        // 1. Tìm và kiểm tra tài khoản nguồn
        BankAccount sourceAccount = bankAccountRepository.findByAccountNumber(request.getSourceAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Không tìm thấy tài khoản nguồn"));

        // Xác thực quyền sở hữu của khách hàng đăng nhập
        if (!sourceAccount.getCustomer().getEmail().equalsIgnoreCase(customerEmail)) {
            throw new BusinessException(403, "Bạn không có quyền sử dụng tài khoản này");
        }

        // Kiểm tra trạng thái tài khoản nguồn
        if (sourceAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản nguồn đang bị khóa hoặc đóng");
        }

        // 2. Tìm và kiểm tra tài khoản đích
        BankAccount destinationAccount = bankAccountRepository.findByAccountNumber(request.getDestinationAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Không tìm thấy tài khoản đích"));

        // Kiểm tra trạng thái tài khoản đích
        if (destinationAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản đích đang bị khóa hoặc đóng");
        }

        // Không cho phép chuyển khoản cho chính mình
        if (sourceAccount.getAccountNumber().equals(destinationAccount.getAccountNumber())) {
            throw new BusinessException(400, "Tài khoản nguồn và tài khoản đích không được trùng nhau");
        }

        // 3. Kiểm tra số dư khả dụng
        BigDecimal amount = request.getAmount();
        if (sourceAccount.getBalance().compareTo(amount) < 0) {
            throw new BusinessException(400, "Số dư tài khoản không đủ để thực hiện giao dịch");
        }

        // 4. Cộng dồn số tiền đã chuyển khoản hôm nay (00:00:00 -> 23:59:59)
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = LocalDate.now().atTime(23, 59, 59, 999999999);

        BigDecimal currentDaySum = transactionHistoryRepository
                .sumAmountBySourceAccountAndCreatedAtBetween(sourceAccount, startOfDay, endOfDay);

        // 5. Kiểm tra hạn mức ngày
        if (currentDaySum.add(amount).compareTo(sourceAccount.getDailyLimit()) > 0) {
            throw new LimitExceededException("Quý khách đã vượt hạn mức giao dịch trong ngày");
        }

        // 6. Trừ tiền nguồn và cộng tiền đích
        sourceAccount.setBalance(sourceAccount.getBalance().subtract(amount));
        destinationAccount.setBalance(destinationAccount.getBalance().add(amount));

        bankAccountRepository.save(sourceAccount);
        bankAccountRepository.save(destinationAccount);

        // 7. Ghi nhận log lịch sử giao dịch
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
        BankAccount account = bankAccountRepository.findByAccountNumber(request.getAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Không tìm thấy tài khoản"));

        // Xác thực quyền sở hữu
        if (!account.getCustomer().getEmail().equalsIgnoreCase(customerEmail)) {
            throw new BusinessException(403, "Bạn không có quyền thay đổi hạn mức của tài khoản này");
        }

        // Cập nhật hạn mức mới
        account.setDailyLimit(request.getDailyLimit());
        bankAccountRepository.save(account);
    }
}
```

---

### --- PROMPT 4: XỬ LÝ NGOẠI LỆ TOÀN CỤC TRẢ VỀ HTTP 429 ---

**[USER PROMPT]**:
> Cần cập nhật cơ chế ném lỗi để khi khách hàng vượt hạn mức chuyển khoản, hệ thống sẽ trả về HTTP Status Code `429 (Too Many Requests)` kèm thông báo `"Quý khách đã vượt hạn mức giao dịch trong ngày"`.
> 1. Viết lớp ngoại lệ `LimitExceededException.java` thừa kế `BusinessException`.
> 2. Viết thêm handler bắt ngoại lệ này trong `GlobalExceptionHandler.java` trả về mã 429.

**[AI RESPONSE]**:
Chào bạn, dưới đây là chi tiết mã nguồn:

1. **Lớp ngoại lệ `LimitExceededException.java`**:
```java
package com.banking.exceptions;

public class LimitExceededException extends BusinessException {
    public LimitExceededException(String message) {
        super(429, message); // Mã HTTP 429 được truyền lên lớp cha
    }
}
```

2. **Cập nhật `GlobalExceptionHandler.java`**:
Chúng ta bổ sung thêm `@ExceptionHandler(LimitExceededException.class)` để định dạng kết quả trả về chuẩn xác:
```java
    @ExceptionHandler(com.banking.exceptions.LimitExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleLimitExceededException(com.banking.exceptions.LimitExceededException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(ApiResponse.error(HttpStatus.TOO_MANY_REQUESTS.value(), ex.getMessage()));
    }
```

---

### --- PROMPT 5: VIẾT UNIT TEST XÁC THỰC NGHIỆP VỤ BẰNG MOCKITO ---

**[USER PROMPT]**:
> Rất tốt. Để đảm bảo hệ thống hoạt động chính xác và không bị lỗi biên dịch hoặc lỗi logic khi deploy, hãy viết các test cases kiểm thử tự động bằng JUnit 5 + Mockito cho `BankAccountService` trong file `BankAccountServiceTest.java`.
> Tôi cần các bài test độc lập không phụ thuộc vào cơ sở dữ liệu thật MySQL:
> 1. Test chuyển khoản thành công dưới hạn mức (giảm số dư tài khoản nguồn, tăng số dư đích, lưu log lịch sử).
> 2. Test chuyển khoản thất bại do vượt hạn mức (phải ném ra `LimitExceededException` với code 429).
> 3. Test cập nhật hạn mức thành công và test cập nhật hạn mức thất bại (trả về lỗi 403 khi đổi hạn mức tài khoản của người khác).

**[AI RESPONSE]**:
Chào bạn, dưới đây là file kiểm thử tự động `BankAccountServiceTest.java` toàn diện sử dụng Mockito để giả lập tầng dữ liệu (Repositories):

```java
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
        
        // Giả lập tài khoản nguồn đã chuyển khoản 40 triệu trong ngày hôm nay
        when(transactionHistoryRepository.sumAmountBySourceAccountAndCreatedAtBetween(
                eq(sourceAccount), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("40000000.0000"));

        // Tổng cộng: 40M + 20M = 60M > 50M (Daily Limit) -> ném ngoại lệ
        LimitExceededException exception = assertThrows(LimitExceededException.class, () -> {
            bankAccountService.transfer(request, "test@example.com");
        });

        assertEquals(429, exception.getCode());
        assertEquals("Quý khách đã vượt hạn mức giao dịch trong ngày", exception.getMessage());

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

        // Tài khoản không thuộc về email "hacker@example.com"
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            bankAccountService.updateDailyLimit(request, "hacker@example.com");
        });

        assertEquals(403, exception.getCode());
        verify(bankAccountRepository, never()).save(any());
    }
}
```
