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
