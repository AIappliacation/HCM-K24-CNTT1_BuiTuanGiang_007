# LỊCH SỬ CÁC CÂU PROMPT ĐIỀU HƯỚNG AI (ITERATIVE PROMPTING HISTORY)
## Môn học: AI-Assisted System Design
## Sinh viên thực hiện: Bùi Tuấn Giang
## Chủ đề: Phân hệ Kiểm soát Hạn mức Chuyển tiền Core Banking

---

### --- PROMPT 1: PHÂN TÍCH BASE CODE VÀ THIẾT KẾ CẤU TRÚC LƯU TRỮ HẠN MỨC ---
**Câu lệnh gửi AI**:
> Chào bạn, tôi đang làm việc trên một dự án Core Banking có sẵn viết bằng Spring Boot + JPA. Yêu cầu nghiệp vụ mới từ Giám đốc Quản trị Rủi ro như sau:
> 1. Mỗi tài khoản ngân hàng (`BankAccount`) cần có một hạn mức chuyển tiền ngày (`Daily Limit`), mặc định là 50,000,000 VND.
> 2. Cần lưu trữ lịch sử giao dịch chuyển tiền để tính tổng tiền đã chuyển trong ngày hiện tại. Hãy thiết kế thực thể `TransactionHistory` sao cho việc truy vấn tổng tiền chuyển trong ngày của một tài khoản là tối ưu nhất.
>
> Hãy đọc cấu trúc Base Code hiện tại, đề xuất trường bổ sung trong `BankAccount` và viết code định nghĩa thực thể `TransactionHistory.java` bằng JPA entity. Đảm bảo cấu trúc chỉ mục (indexing) phù hợp để câu lệnh tính tổng tiền chạy cực nhanh dưới DB.

**Kết quả phản hồi của AI**:
*   AI đề xuất thêm trường `dailyLimit` (BigDecimal, default 50M) vào `BankAccount`.
*   AI sinh code thực thể `TransactionHistory.java` sử dụng `@Index` hợp phần: `@Index(name = "idx_source_account_created_at", columnList = "source_account_id, created_at")`.
*   Giải thích rõ: Index này giúp lọc theo tài khoản nguồn và ngày hiện tại trong thời gian O(log N).

---

### --- PROMPT 2: VIẾT TRUY VẤN JPQL TÍNH TỔNG TIỀN GIAO DỊCH TỐI ƯU ---
**Câu lệnh gửi AI**:
> Tuyệt vời, việc đánh chỉ mục hợp phần `(source_account_id, created_at)` là chính xác. Bây giờ tôi cần viết repository cho thực thể này.
> Hãy viết interface `TransactionHistoryRepository.java` kế thừa `JpaRepository`.
> Viết một câu truy vấn JPQL sử dụng `@Query` để tính tổng số tiền (`SUM`) mà một tài khoản nguồn cụ thể đã chuyển đi trong ngày hôm nay (từ `00:00:00` đến `23:59:59` của ngày hiện tại). Sử dụng hàm `COALESCE` để tránh trả về giá trị null nếu tài khoản chưa thực hiện giao dịch nào trong ngày.

**Kết quả phản hồi của AI**:
*   AI sinh interface `TransactionHistoryRepository` với method `@Query` sử dụng hàm `COALESCE(SUM(t.amount), 0)`.
*   Nhận tham số `sourceAccount`, `startOfDay`, và `endOfDay`.

---

### --- PROMPT 3: LẬP TRÌNH CORE LOGIC API CHUYỂN KHOẢN VÀ CHECK HẠN MỨC ---
**Câu lệnh gửi AI**:
> Tiếp theo, hãy viết lớp nghiệp vụ `BankAccountService.java` xử lý giao dịch chuyển khoản.
> Quy trình nghiệp vụ cần tuân thủ các bước sau:
> 1. Tìm kiếm tài khoản nguồn và đích bằng phương thức `findByAccountNumber` tối ưu (tránh load toàn bộ DB).
> 2. Kiểm tra tính hợp lệ của tài khoản: Phải tồn tại, trạng thái phải là `ACTIVE`, tài khoản nguồn phải thuộc về khách hàng đang đăng nhập (`customerEmail`).
> 3. Kiểm tra số dư tài khoản nguồn xem có đủ chuyển tiền không.
> 4. Cộng dồn số tiền đã chuyển hôm nay từ DB. So sánh: `tổng_đã_chuyển + số_tiền_giao_dịch_mới > dailyLimit`. Nếu vượt quá, ném ra ngoại lệ `LimitExceededException` với thông báo `"Quý khách đã vượt hạn mức giao dịch trong ngày"`.
> 5. Nếu hợp lệ, trừ tiền tài khoản nguồn, cộng tiền tài khoản đích và ghi log vào bảng lịch sử giao dịch.
> 6. Sử dụng `@Transactional` để đảm bảo tính nguyên tử (Atomicity), tránh lỗi Race Condition.
>
> Ngoài ra, viết thêm hàm cập nhật hạn mức ngày `updateDailyLimit` để khách hàng tự điều chỉnh tăng/giảm hạn mức của mình.

**Kết quả phản hồi của AI**:
*   AI viết toàn bộ logic trong `BankAccountService.java` đáp ứng đầy đủ các bước kiểm tra nghiệp vụ và xử lý giao dịch nguyên tử.
*   Cập nhật `BankAccountRepository.java` để bổ sung phương thức truy vấn tối ưu `findByAccountNumber(String accountNumber)`.

---

### --- PROMPT 4: XỬ LÝ NGOẠI LỆ TOÀN CỤC TRẢ VỀ HTTP 429 ---
**Câu lệnh gửi AI**:
> Bây giờ hãy xử lý phần ngoại lệ. Khi lỗi vượt hạn mức xảy ra, hệ thống cần trả về HTTP Status Code `429 (Too Many Requests)` hoặc `403 (Forbidden)` kèm thông báo `"Quý khách đã vượt hạn mức giao dịch trong ngày"`.
> 1. Hãy tạo lớp ngoại lệ `LimitExceededException.java` kế thừa từ `BusinessException` có sẵn của dự án, mặc định mã lỗi là 429.
> 2. Cập nhật `GlobalExceptionHandler.java` để bắt ngoại lệ `LimitExceededException` và trả về `ResponseEntity` với mã trạng thái HTTP là 429 cùng thông điệp lỗi chuẩn xác.

**Kết quả phản hồi của AI**:
*   AI tạo lớp `LimitExceededException`.
*   AI bổ sung `@ExceptionHandler` chuyên biệt trong `GlobalExceptionHandler` bắt và chuyển hóa ngoại lệ thành HTTP 429.

---

### --- PROMPT 5: VIẾT UNIT TEST XÁC THỰC NGHIỆP VỤ BẰNG MOCKITO ---
**Câu lệnh gửi AI**:
> Hãy viết các trường hợp kiểm thử tự động (Unit Tests) trong file `BankAccountServiceTest.java` để kiểm thử logic này mà không cần kết nối cơ sở dữ liệu MySQL thật (sử dụng JUnit 5 + Mockito).
> Cần kiểm thử ít nhất:
> 1. Trường hợp chuyển khoản thành công dưới hạn mức: số dư tài khoản cập nhật chính xác và log lịch sử được ghi nhận.
> 2. Trường hợp chuyển khoản vượt hạn mức: ném ra đúng ngoại lệ `LimitExceededException` với HTTP Code 429 và thông báo lỗi.
> 3. Trường hợp cập nhật hạn mức thành công và trường hợp cố tình cập nhật hạn mức của tài khoản không thuộc sở hữu (phải ném lỗi 403).

**Kết quả phản hồi của AI**:
*   AI sinh file `BankAccountServiceTest.java` hoàn chỉnh, sử dụng Mockito mock các repository, bao quát toàn bộ các kịch bản kiểm thử nghiệp vụ quan trọng.
