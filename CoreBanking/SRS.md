# TÀI LIỆU ĐẶC TẢ YÊU CẦU PHẦN MỀM (SRS)
## HỆ THỐNG KIỂM SOÁT HẠN MỨC VÀ CẢNH BÁO CHUYỂN TIỀN TRỰC TUYẾN (CORE BANKING LIMIT CONTROLS & WARNINGS)

| Thông Tin Tài Liệu | Chi Tiết |
| :--- | :--- |
| **Tên dự án** | Phân hệ Kiểm soát Hạn mức Chuyển tiền & Cảnh báo rủi ro |
| **Môn học** | AI-Assisted System Design |
| **Sinh viên thực hiện** | Bùi Tuấn Giang |
| **Vai trò thiết kế** | IT Consultant & Senior System Analyst |
| **Phiên bản** | 1.0.0 |
| **Ngày lập** | 21/07/2026 |

---

## 1. Giới thiệu tổng quan hệ thống (System Overview)
Hệ thống Kiểm soát Hạn mức và Cảnh báo Chuyển tiền Trực tuyến (**Core Banking Limit Control System**) là một cải tiến bảo mật tối quan trọng nhằm bảo vệ tài sản của khách hàng trước làn sóng lừa đảo công nghệ cao và các hình thức chiếm đoạt tài khoản trực tuyến ngày càng tinh vi.

Mục tiêu cốt lõi của phân hệ bao gồm:
*   **Quản lý rủi ro giao dịch**: Thiết lập ngưỡng giao dịch tối đa trong ngày (Daily Limit) đối với từng tài khoản để giới hạn tổn thất tối đa khi tài khoản bị xâm nhập.
*   **Kiểm soát thời gian thực (Real-time enforcement)**: Tự động cộng dồn và đối chiếu tổng số tiền chuyển trong ngày của tài khoản trước khi thực hiện giao dịch mới. Chặn đứng giao dịch ngay lập tức nếu phát hiện vượt hạn mức cho phép.
*   **Trao quyền cho khách hàng**: Cung cấp API cho phép khách hàng chủ động điều chỉnh tăng hoặc giảm hạn mức ngày linh hoạt theo nhu cầu sử dụng thực tế.
*   **Trải nghiệm người dùng thông minh**: Cung cấp thông điệp cảnh báo rõ ràng và mã trạng thái HTTP chuẩn mực khi giao dịch bị từ chối do vượt hạn mức.

---

## 2. Phạm vi hệ thống (System Scope)
Phân hệ được tích hợp trực tiếp vào nhân Core Banking hiện tại, tác động trực tiếp lên luồng chuyển khoản tài chính:
1.  **Mở rộng Cấu trúc lưu trữ**: Bổ sung trường hạn mức ngày `daily_limit` vào tài khoản ngân hàng và thiết lập thực thể `transaction_histories` ghi nhận nhật ký giao dịch.
2.  **Xử lý Logic nghiệp vụ tối ưu**: Sử dụng truy vấn JPQL/SQL tổng hợp (`SUM()`) tối ưu kết hợp chỉ mục (indexes) để giảm thiểu tối đa độ trễ xử lý (latency) của API chuyển khoản.
3.  **Tích hợp Xử lý ngoại lệ toàn cục**: Cấu hình phản hồi HTTP Status Code `429 (Too Many Requests)` kèm thông điệp cảnh báo đồng nhất để Client có thể bắt lỗi hiển thị cảnh báo lên màn hình người dùng.

---

## 3. Thiết kế Cấu trúc Lưu trữ (Database Schema Design)

### 3.1. Thiết kế Thực thể BankAccount (Tài khoản ngân hàng)
Mỗi tài khoản ngân hàng (`bank_accounts`) bổ sung thêm cột lưu trữ hạn mức:
*   `daily_limit` (BigDecimal, Precision: 19, Scale: 4): Hạn mức giao dịch tối đa trong ngày (mặc định: `50,000,000.0000 VND`).

### 3.2. Thiết kế Thực thể TransactionHistory (Lịch sử giao dịch)
Thực thể `transaction_histories` dùng để ghi nhận các giao dịch chuyển tiền thành công, đóng vai trò làm dữ liệu cộng dồn:
*   `id` (BigInt, PK, Auto-increment): Khóa chính tự tăng.
*   `source_account_id` (BigInt, FK): Liên kết đến tài khoản chuyển tiền đi (`bank_accounts`).
*   `destination_account_number` (Varchar, Length: 50): Số tài khoản nhận tiền.
*   `amount` (BigDecimal, Precision: 19, Scale: 4): Số tiền thực hiện chuyển.
*   `description` (Varchar, Length: 255): Nội dung chuyển tiền.
*   `created_at` (Timestamp): Thời điểm thực hiện giao dịch (được gán tự động tại thời điểm Persist).

### 3.3. Giải pháp Tối ưu hóa Database (Indexing)
Để tối ưu hóa hiệu năng câu lệnh `SUM()` cộng dồn, một Chỉ mục Hợp phần (Compound Index) được định nghĩa trên bảng lịch sử giao dịch:
*   **Index Name**: `idx_source_account_created_at`
*   **Column List**: `(source_account_id, created_at)`

> [!TIP]
> Việc tạo index hợp phần này giúp cơ sở dữ liệu thực hiện quét vùng chỉ mục (Index Range Scan) cực nhanh dựa trên khóa tài khoản nguồn và khoảng thời gian của ngày hiện tại, tránh được việc quét toàn bộ bảng (Full Table Scan) khi số lượng bản ghi lịch sử giao dịch lên đến hàng triệu dòng.

---

## 4. Sơ đồ Thực thể liên kết (ERD Diagram)

Sơ đồ ERD mô tả mối liên hệ giữa các thực thể cốt lõi tham gia vào luồng kiểm soát hạn mức:

```mermaid
erDiagram
    CUSTOMERS ||--o{ BANK_ACCOUNTS : "owns"
    BANK_ACCOUNTS ||--o{ TRANSACTION_HISTORIES : "initiates"

    CUSTOMERS {
        int id PK "Khóa chính"
        string full_name "Họ tên khách hàng"
        string email UK "Địa chỉ email đăng nhập"
        string password "Mật khẩu mã hóa"
        string phone_number UK "Số điện thoại"
        string identity_number UK "Số CCCD"
        string role "Vai trò (CUSTOMER/ADMIN)"
        string status "Trạng thái hoạt động"
    }

    BANK_ACCOUNTS {
        int id PK "Khóa chính"
        string account_number UK "Số tài khoản ngân hàng"
        decimal balance "Số dư tài khoản hiện tại"
        decimal daily_limit "Hạn mức chuyển tiền trong ngày"
        string currency "Loại tiền tệ (VND/USD)"
        string account_type "Loại tài khoản (CHECKING/SAVINGS)"
        string status "Trạng thái (ACTIVE/LOCKED)"
        datetime created_at "Thời điểm mở tài khoản"
    }

    TRANSACTION_HISTORIES {
        int id PK "Khóa chính"
        int source_account_id FK "Tài khoản nguồn gửi tiền"
        string destination_account_number "Số tài khoản đích nhận tiền"
        decimal amount "Số tiền chuyển"
        string description "Nội dung chuyển tiền"
        datetime created_at "Thời gian giao dịch (Index)"
    }
```

---

## 5. Thuật toán Tính toán & Kiểm soát Hạn mức (Pseudo-code)

Giải thuật dưới đây thực hiện kiểm tra và cộng dồn hạn mức giao dịch trong khoảng thời gian từ `00:00:00` đến thời điểm hiện tại của ngày giao dịch:

```plaintext
HÀM thucHienChuyenKhoan(request, emailKhachHang)
    BẮT ĐẦU GIAO DỊCH (Transaction Start)
    
    // 1. Kiểm tra tài khoản nguồn
    sourceAccount = tai_khoan_repository.findByAccountNumber(request.sourceAccountNumber)
    NẾU sourceAccount KHÔNG TỒN TẠI THÌ:
        NÉM RA NGOẠI LỆ BusinessException(404, "Không tìm thấy tài khoản nguồn")
    
    // 2. Xác thực quyền sở hữu
    NẾU sourceAccount.customer.email != emailKhachHang THÌ:
        NÉM RA NGOẠI LỆ BusinessException(403, "Bạn không có quyền sử dụng tài khoản này")
        
    // 3. Kiểm tra trạng thái tài khoản
    NẾU sourceAccount.status != ACTIVE THÌ:
        NÉM RA NGOẠI LỆ BusinessException(400, "Tài khoản nguồn đang bị khóa hoặc đóng")

    // 4. Kiểm tra tài khoản đích
    destinationAccount = tai_khoan_repository.findByAccountNumber(request.destinationAccountNumber)
    NẾU destinationAccount KHÔNG TỒN TẠI THÌ:
        NÉM RA NGOẠI LỆ BusinessException(404, "Không tìm thấy tài khoản đích")

    NẾU destinationAccount.status != ACTIVE THÌ:
        NÉM RA NGOẠI LỆ BusinessException(400, "Tài khoản đích đang bị khóa hoặc đóng")
        
    NẾU sourceAccount.accountNumber == destinationAccount.accountNumber THÌ:
        NÉM RA NGOẠI LỆ BusinessException(400, "Tài khoản nguồn và đích trùng nhau")

    // 5. Kiểm tra số dư tài khoản nguồn
    NẾU sourceAccount.balance < request.amount THÌ:
        NÉM RA NGOẠI LỆ BusinessException(400, "Số dư tài khoản không đủ")

    // 6. Tính toán hạn mức ngày hiện tại (Thời gian: 00:00:00 -> Hiện tại)
    startOfDay = batDauNgayHienTai() // Ví dụ: 2026-07-21T00:00:00
    endOfDay = ketThucNgayHienTai()   // Ví dụ: 2026-07-21T23:59:59.999
    
    // Thực thi câu lệnh SQL/JPQL SUM tối ưu có INDEX
    tongTienDaChuyenTrongNgay = transaction_repository.sumAmountByAccountAndDateBetween(
        sourceAccount, startOfDay, endOfDay
    )

    // 7. Kiểm tra điều kiện vượt hạn mức
    NẾU (tongTienDaChuyenTrongNgay + request.amount) > sourceAccount.dailyLimit THÌ:
        NÉM RA NGOẠI LỆ LimitExceededException("Quý khách đã vượt hạn mức giao dịch trong ngày")

    // 8. Thực hiện trừ/cộng số dư tài khoản
    sourceAccount.balance = sourceAccount.balance - request.amount
    destinationAccount.balance = destinationAccount.balance + request.amount
    
    tai_khoan_repository.save(sourceAccount)
    tai_khoan_repository.save(destinationAccount)

    // 9. Ghi nhận log giao dịch thành công để làm cơ sở tính sum() lần sau
    logGiaoDich = taoLogGiaoDich(sourceAccount, destinationAccount.accountNumber, request.amount, request.description)
    transaction_repository.save(logGiaoDich)

    CAM KẾT GIAO DỊCH (Transaction Commit - ACID)
KHÁNH THÚC HÀM
```

---

## 6. Danh sách API Đặc tả (API Endpoints Specification)

### 6.1. API Thực hiện Chuyển khoản (Core Transfer API)
*   **Endpoint**: `POST /api/v1/bankAccounts/transfer`
*   **Headers**: `Authorization: Bearer <JWT_TOKEN>`
*   **Request Body** (JSON):
    ```json
    {
      "sourceAccountNumber": "111111",
      "destinationAccountNumber": "222222",
      "amount": 10000000.00,
      "description": "Chuyển khoản thanh toán tiền mua hàng"
    }
    ```
*   **Response Thành công** (HTTP 200 OK):
    ```json
    {
      "status": 200,
      "message": "Chuyển khoản thành công",
      "data": null
    }
    ```
*   **Response Thất bại do vượt hạn mức** (HTTP 429 Too Many Requests):
    ```json
    {
      "status": 429,
      "message": "Quý khách đã vượt hạn mức giao dịch trong ngày",
      "data": null
    }
    ```

### 6.2. API Cập nhật Hạn mức Ngày (Update Daily Limit API)
*   **Endpoint**: `PUT /api/v1/bankAccounts/limit`
*   **Headers**: `Authorization: Bearer <JWT_TOKEN>`
*   **Request Body** (JSON):
    ```json
    {
      "accountNumber": "111111",
      "dailyLimit": 75000000.00
    }
    ```
*   **Response Thành công** (HTTP 200 OK):
    ```json
    {
      "status": 200,
      "message": "Cập nhật hạn mức ngày thành công",
      "data": null
    }
    ```

---

## 7. Cơ chế Xử lý Ngoại lệ (Global Exception Handling)
Hệ thống sử dụng `@RestControllerAdvice` trong cấu trúc [GlobalExceptionHandler](file:///d:/Doanhnghiep/AI_Aplication/baitap/HCM-K24-CNTT1-BuiTuanGiang_007/CoreBanking/src/main/java/com/banking/advice/GlobalExceptionHandler.java) để bắt ngoại lệ `LimitExceededException`. 

Mã phản hồi HTTP tương ứng được xuất ra là `429 (Too Many Requests)` nhằm tuân thủ chuẩn Restful API khi giới hạn nghiệp vụ bị vượt quá, đi kèm cấu trúc JSON đồng nhất:
```json
{
  "status": 429,
  "message": "Quý khách đã vượt hạn mức giao dịch trong ngày",
  "data": null
}
```
Cơ chế này bảo mật toàn vẹn thông tin hệ thống, đồng thời cung cấp trải nghiệm cảnh báo rõ ràng cho ứng dụng Client UI hiển thị trực quan tới khách hàng.
