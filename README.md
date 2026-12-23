# base-service

Base Spring Boot dùng để thực hành: kết nối Oracle, xác thực bằng Keycloak, kèm một module mẫu đi đủ các tầng
`controller → service → repository (JPA + custom)`.

| | |
|---|---|
| Ngôn ngữ / framework | Java 25, Spring Boot 4.0 (Web MVC, Security, Data JPA) |
| Database | Oracle (ojdbc8), pool HikariCP |
| Xác thực | Keycloak (JWT, OAuth2 resource server) |
| Context path / cổng | `/v1/base/`, cổng `8080` |
| Swagger UI | `http://localhost:8080/v1/base/swagger-ui.html` |

## Chuẩn bị

1. **JDK 25.** Kiểm tra bằng `java -version`. JDK cũ hơn sẽ báo lỗi `invalid target release: 25` khi build.
2. **Tài khoản Oracle** (user `demo_dev`) và **thông tin Keycloak** (URL, realm, client id): do người hướng dẫn cấp.
3. **Tạo file cấu hình riêng của máy mình:** copy
   `src/main/resources/config/base-config-local.properties.example` thành `base-config-local.properties`
   (cùng thư mục) rồi điền giá trị được cấp. File này đã nằm trong `.gitignore`, không commit lên git.
4. **Tạo bảng cho module mẫu:** đăng nhập Oracle bằng user `demo_dev` (SQL Developer, DBeaver...) và chạy
   `scripts/db/14122026_1_example_item.sql`.

## Chạy

```powershell
.\mvnw.cmd spring-boot:run
```

Hoặc mở project bằng IntelliJ IDEA và chạy lớp `BaseServiceApplication`.

Chạy test (không cần database):

```powershell
.\mvnw.cmd test
```

## Gọi thử API

Mọi API (trừ Swagger và `/actuator/health`) cần access token của Keycloak:

1. Lấy access token từ Keycloak (cách lấy do người hướng dẫn chỉ, tuỳ client được cấp).
2. Mở Swagger UI, bấm **Authorize**, dán token (không gõ chữ `Bearer`).
3. Gọi thử nhóm API `ExampleItemController`:

| Method | Đường dẫn (sau `/v1/base`) | Việc |
|---|---|---|
| GET | `/api/example-items?keyword=&status=&page=0&size=20` | Tìm kiếm, phân trang |
| GET | `/api/example-items/stats?status=` | Thống kê theo trạng thái (gọi thủ tục) |
| GET | `/api/example-items/{itemId}` | Chi tiết |
| POST | `/api/example-items` | Thêm |
| PUT | `/api/example-items/{itemId}` | Sửa |
| DELETE | `/api/example-items/{itemId}` | Xoá |

Mọi API trả cùng một dạng body:

```json
{ "success": true, "content": { "itemId": 1, "itemCode": "ITEM-001" }, "traceId": "5f0c..." }
```

```json
{ "success": false, "errorCode": "EXAMPLE_ITEM_NOT_FOUND", "errorMessage": "Không tìm thấy mặt hàng có id 99", "traceId": "5f0c..." }
```

`traceId` cũng có trong header `trace-id` và trong từng dòng log của request đó: khi API lỗi, tìm giá trị này
trong log để thấy toàn bộ diễn biến.

## Cấu trúc source

```
src/main/java/com/viettel/erp
├── BaseServiceApplication.java
├── common/                  hạ tầng dùng chung, không chứa nghiệp vụ
│   ├── config/              datasource Oracle + JPA, Swagger
│   ├── security/            xác thực JWT Keycloak, phân quyền theo URL
│   ├── context/             UserContext: thông tin user của request hiện tại
│   ├── exception/           BusinessException, GlobalExceptionHandler
│   ├── web/                 ResponseData, PageResponse, trace id
│   └── util/                DBUtils (hỗ trợ gọi thủ tục bằng JDBC)
└── example/                 module mẫu, mỗi nghiệp vụ mới là một package ngang hàng với package này
    ├── controller/
    ├── service/
    ├── repository/          JpaRepository + CustomRepository (impl/ chứa phần tự viết)
    ├── entity/
    ├── dto/
    └── constant/

src/main/resources
├── application.yaml         cấu hình chung, khai báo các file config được nạp
├── config/                  base-config-oracle / keycloak / security-rules / local
└── logback-spring.xml

scripts/db/                  script tạo bảng, thủ tục (chạy tay theo thứ tự tên file)
scripts/dba/                 script dành cho người quản trị DB (tạo user)
docs/                        tài liệu
```

## Tài liệu

- [docs/project-structure.md](docs/project-structure.md): từng tầng làm gì, một request đi qua những đâu, các
  bước thêm một module mới.
- [docs/code-standards.md](docs/code-standards.md): quy chuẩn code phải theo.

## Lỗi thường gặp

| Hiện tượng | Nguyên nhân |
|---|---|
| `invalid target release: 25` khi build | `JAVA_HOME` chưa trỏ vào JDK 25 |
| Không khởi động được, log có `ORA-01017` / `ORA-12154` / `IO Error` | Sai user / mật khẩu / URL trong `base-config-local.properties`, hoặc chưa tạo file này |
| Gọi API nhận `401` | Chưa gắn token, token hết hạn, hoặc `keycloak.*` không đúng realm cấp token |
| Gọi API nhận `ORA-00942: table or view does not exist` | Chưa chạy script trong `scripts/db/` bằng user `demo_dev` |

---

## Bài tập Quản lý kho (`com.viettel.erp.inventory`)

### 1. Khởi tạo Database Oracle

Chạy tuần tự 2 script bằng user ứng dụng (ví dụ `demo_dev`):

1. `scripts/db/23122026_1_inventory_schema.sql`: tạo 5 bảng (`WAREHOUSE`, `PRODUCT`, `STOCK`, `STOCK_TRANS`, `STOCK_TRANS_DETAIL`), 5 sequence, index cho mọi cột FK mềm (không tạo `FOREIGN KEY` trên DB), `COMMENT` rõ đích FK mềm, `CHECK (QUANTITY >= 0)` trên `STOCK`, và unique constraints.
2. `scripts/db/23122026_2_inventory_seed_data.sql`: sinh dữ liệu mẫu (3 kho `K01`..`K03`, 200 sản phẩm `SP001`..`SP200`, 2.000 phiếu rải trong 6 tháng gần nhất gồm `IMPORT` / `EXPORT` / `TRANSFER`), đảm bảo `STOCK.QUANTITY` khớp 100% với các phiếu `CONFIRMED`.

### 2. Danh sách API (sau context path `/v1/base`)

| Method | Endpoint | Chức năng |
|---|---|---|
| POST / GET / PUT / DELETE | `/api/v1/warehouses` (`/{code}`) | CRUD danh mục kho, xóa mềm `INACTIVE`, optimistic locking bằng `version` |
| POST / GET / PUT / DELETE | `/api/v1/products` (`/{code}`) | CRUD danh mục sản phẩm, xóa mềm `INACTIVE`, optimistic locking bằng `version` |
| POST | `/api/v1/stock-trans` | Tạo phiếu nháp (`DRAFT`) gồm `IMPORT` / `EXPORT` / `TRANSFER` (1..100 dòng) |
| PUT | `/api/v1/stock-trans/{code}` | Sửa phiếu (chỉ khi `DRAFT`), thay toàn bộ danh sách dòng |
| POST | `/api/v1/stock-trans/{code}/confirm` | Xác nhận phiếu (2 implementation: `PessimisticStockTransConfirmService` `@Primary`, `OptimisticStockTransConfirmService`) |
| POST | `/api/v1/stock-trans/{code}/cancel` | Hủy phiếu (hoàn tồn kho nếu `CONFIRMED`, chặn nếu làm tồn âm) |
| GET | `/api/v1/stock-trans/{code}` | Xem chi tiết phiếu kèm các dòng |
| GET | `/api/v1/stock-trans` | Tra cứu danh sách phiếu (khoảng ngày ≤ 31 ngày, phân trang ≤ 100) |
| GET | `/api/v1/stocks` | Tra cứu tồn kho hiện tại (mặc định chỉ lấy tồn > 0, phân trang ≤ 100) |
| GET | `/api/v1/stocks/card` | Thẻ kho (≤ 3 tháng), `balanceAfter` tính bằng SQL window function `SUM(...) OVER (ORDER BY ...)` |

Chuẩn mã lỗi HTTP: `400` sai dữ liệu (kèm danh sách trường lỗi trong `content`), `404` không tìm thấy, `409` trùng mã hoặc xung đột `version` / timeout khóa, `422` vi phạm nghiệp vụ (thiếu tồn, trạng thái không hợp lệ, còn tồn kho/phiếu DRAFT khi vô hiệu hóa).

### 3. Giải thích cơ chế `@Transactional` (xem test `TransactionalPitfallDemoTest`)

1. **Vì sao gọi nội bộ cùng class (*self-invocation*) không có tác dụng?**
   - Spring triển khai `@Transactional` bằng **AOP proxy** bao quanh bean. Transaction chỉ được mở/commit/rollback khi lời gọi đi **từ bean bên ngoài qua proxy** vào method `@Transactional`.
   - Khi method A gọi trực tiếp `this.methodB()` trong cùng class, lời gọi bỏ qua proxy nên interceptor của `@Transactional` không chạy (không mở transaction mới, không rollback khi có lỗi).
   - **Cách khắc phục trong project:** tách phần cần mở transaction mới sang bean riêng (`StockTransConfirmTxExecutor`), nhờ đó vòng lặp retry của `OptimisticStockTransConfirmService` luôn chạy ngoài transaction và mỗi lần thử lại là một transaction độc lập.

2. **Vì sao *checked exception* mặc định không rollback?**
   - Theo thiết kế mặc định của Spring (`DefaultTransactionAttribute.rollbackOn`), `@Transactional` chỉ tự động rollback với **unchecked exception** (`RuntimeException` và `Error`), còn **checked exception** (kế thừa trực tiếp `Exception`) được xem là lỗi nghiệp vụ có thể dự đoán nên transaction vẫn **commit**.
   - **Cách khắc phục:** khai báo rõ `@Transactional(rollbackFor = Exception.class)` (hoặc ném `BusinessException` kế thừa `RuntimeException` như đang dùng trong toàn project).

### 4. So sánh xử lý đồng thời: Optimistic vs Pessimistic Locking

Kịch bản thực nghiệm (`StockTransConcurrencyIntegrationTest`, chạy trên H2 `MODE=Oracle` qua `ExecutorService` 20 threads cùng xác nhận 20 phiếu xuất, mỗi phiếu xuất `8` sản phẩm từ tồn đầu `100` — tối đa `12` phiếu được phép thành công, tồn cuối mong đợi = `4`):

| Cơ chế | Số phiếu thành công | Số phiếu thất bại | Thời gian chạy | Tồn cuối | Kiểm tra `100 - 8 × thành công = tồn cuối` |
|---|---:|---:|---:|---:|---|
| **Pessimistic** (`SELECT ... FOR UPDATE`, lock timeout 5s) | 12 | 8 | 28 ms | 4 | Đạt (`100 - 96 = 4`) |
| **Optimistic** (`@Version`, retry tối đa 3 lần) | 12 | 8 | 64 ms | 4 | Đạt (`100 - 96 = 4`) |

Cả hai đều khóa/xử lý theo thứ tự cố định `(WAREHOUSE_ID, PRODUCT_ID)` tăng dần để tránh deadlock (kể cả khi 2 phiếu chuyển kho ngược chiều `K01 → K02` và `K02 → K01` chạy đồng thời).

**Khi nào nên chọn cách nào:**

- **Optimistic Locking (`@Version`):** phù hợp khi **tỉ lệ xung đột thấp** (nhiều sản phẩm khác nhau, đọc nhiều ghi ít), cần thông lượng cao và không muốn giữ row lock trên DB lâu. Khi xung đột cao, các luồng phải retry nhiều lần (tốn thêm thời gian và CPU) hoặc trả `409 Conflict` cho client.
- **Pessimistic Locking (`SELECT ... FOR UPDATE`):** phù hợp khi **xung đột cao trên cùng một bản ghi** (hot SKU, flash sale, kho trung tâm ít mã hàng bán chạy), cần đảm bảo thứ tự xử lý tuần tự và trả ngay lý do nghiệp vụ (thiếu hàng) thay vì lỗi retry/409. Cần luôn **sắp xếp thứ tự khóa cố định** và **đặt lock timeout** để tránh deadlock và treo kết nối.

### 5. Chạy bộ kiểm thử

```powershell
# Chạy toàn bộ unit test (không cần DB)
.\mvnw.cmd test

# Chạy thêm integration / concurrency / transfer / đối chiếu thẻ kho trực tiếp trên Oracle DB
.\mvnw.cmd test -Doracle.it=true
```

*(Lưu ý: các test Oracle IT sẽ xóa sạch dữ liệu bảng `WAREHOUSE`, `PRODUCT`, `STOCK`, `STOCK_TRANS`, `STOCK_TRANS_DETAIL` trước mỗi test case — chỉ chạy `-Doracle.it=true` trên schema test riêng.)*
