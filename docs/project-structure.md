# Cấu trúc source

## Nguyên tắc chia package

Package gốc `com.viettel.erp` chỉ có hai loại package con:

- `common`: hạ tầng dùng chung (cấu hình, bảo mật, xử lý lỗi, tiện ích). Không chứa nghiệp vụ.
- Một package cho mỗi nhóm nghiệp vụ (`example`, sau này `product`, `customer`...). Bên trong chia theo tầng:
  `controller`, `service`, `repository`, `entity`, `dto`, `constant`.

Lớp mới đặt vào đúng nhóm nghiệp vụ của nó. Chỉ đưa vào `common` khi có từ hai nhóm nghiệp vụ trở lên cùng dùng.

## Các tầng và trách nhiệm

| Tầng | Làm gì | Không làm gì |
|---|---|---|
| `controller` | Khai báo route, nhận và validate tham số (`@Valid`), gọi **một** hàm service, bọc kết quả bằng `ResponseDataConfiguration.success(...)` | Viết logic nghiệp vụ, gọi repository, tự try-catch để dựng response lỗi |
| `service` | Logic nghiệp vụ, kiểm tra điều kiện, mở transaction (`@Transactional`), đổi entity ↔ DTO | Biết về HTTP (request, response, status của servlet), viết SQL |
| `repository` | Đọc ghi database | Kiểm tra nghiệp vụ |
| `entity` | Ánh xạ bảng database | Trả thẳng ra client |
| `dto` | Dữ liệu vào / ra của API, dòng kết quả của thủ tục | Chứa logic |

Chiều phụ thuộc chỉ đi một hướng: `controller → service → repository`. Tầng dưới không gọi ngược tầng trên.

## Một request đi qua những đâu

Ví dụ `POST /v1/base/api/example-items`:

1. `TraceIdFilter` gắn trace id cho request (MDC + header `trace-id`).
2. Spring Security (`WebSecurityConfig`) kiểm token: chữ ký, hạn dùng, realm. Sai → `401`.
   `JwtAuthConverter` đổi role trong token thành `ROLE_xxx`. Sau đó xét rule theo URL trong
   `base-config-security-rules.yml`. Không đủ quyền → `403`.
3. `ExampleItemController.create` nhận body. `@Valid` kiểm các ràng buộc khai báo trên `ExampleItemCreateRequest`.
   Sai → `GlobalExceptionHandler` trả `400` kèm message của ràng buộc đầu tiên bị vi phạm.
4. `ExampleItemService.create` mở transaction, kiểm tra trùng mã (ném `BusinessException` nếu trùng), lấy username
   từ `UserContext`, lưu qua `ExampleItemRepository`.
5. Hàm service kết thúc bình thường → commit. Ném exception → rollback.
6. Controller bọc kết quả vào `ResponseData`. Mọi exception chưa được xử lý đi tới `GlobalExceptionHandler` và
   cũng thành `ResponseData` (`success = false`).

## Repository: JPA và custom

Một repository gồm hai phần, client của nó (service) chỉ thấy một interface duy nhất:

```
example/repository/
├── ExampleItemRepository.java            extends JpaRepository<ExampleItem, Long>, ExampleItemCustomRepository
├── ExampleItemCustomRepository.java      khai báo các hàm tự viết
└── impl/
    └── ExampleItemCustomRepositoryImpl.java
```

| Nhu cầu | Dùng | Ví dụ trong source |
|---|---|---|
| Thêm / sửa / xoá / tìm theo id, điều kiện cố định trên một bảng | Hàm có sẵn của `JpaRepository` hoặc hàm đặt tên theo quy tắc Spring Data | `findById`, `save`, `existsByItemCode` |
| Điều kiện tìm kiếm tuỳ chọn, phân trang, join nhiều bảng | SQL động qua `EntityManager` trong `CustomRepositoryImpl` | `search` |
| Gọi thủ tục Oracle | JDBC `CallableStatement` + `DBUtils` trong `CustomRepositoryImpl` | `statByStatus` |

Spring Data tự ghép phần custom vào repository nhờ tên lớp: `ExampleItemCustomRepository` + `Impl`. Đặt sai tên
thì ứng dụng báo lỗi khi khởi động (`No property 'search' found for type 'ExampleItem'`).

## Bảng của mình và bảng có sẵn

- **Bảng tự tạo** (như `EXAMPLE_ITEM`) nằm trong schema của user kết nối (`demo_dev`): entity và SQL không cần ghi
  tên schema.
- **Bảng / thủ tục có sẵn của schema khác** (ví dụ `ERP`): user `demo_dev` phải được cấp quyền trên từng đối tượng
  (xem `scripts/dba/create_user_demo_dev.sql`), và phải ghi rõ schema:

  ```java
  @Entity
  @Table(schema = "ERP", name = "MD_STORE")
  public class Store { ... }
  ```

  ```java
  DBUtils.prepareCallStored("ERP.MD_STORE_SEL", 2)
  ```

  Không sửa cấu trúc bảng có sẵn. Tên cột của các bảng ERP cũ thường viết liền không gạch dưới (`STOREID`,
  `STORENAME`): giữ nguyên trong `@Column(name = "STOREID")`, field Java vẫn viết camelCase (`storeId`).

## Cấu hình

`application.yaml` nạp lần lượt các file trong `src/main/resources/config/`; file sau ghi đè file trước:

| File | Nội dung | Commit? |
|---|---|---|
| `base-config-oracle.properties` | Kết nối Oracle (giá trị mẫu), pool Hikari, Hibernate | Có |
| `base-config-keycloak.properties` | Thông tin Keycloak (giá trị mẫu) | Có |
| `base-config-security-rules.yml` | Phân quyền theo URL | Có |
| `base-config-local.properties` | Giá trị thật của máy mình: URL / user / mật khẩu DB, Keycloak | **Không** |

Mọi key của datasource và JPA nằm dưới tiền tố `base-service.` (`config-prefix.erp-database` trong
`application.yaml`); `DatasourceErpConfig` đọc theo tiền tố này để tạo `DataSource`, `EntityManagerFactory` và
transaction manager.

## Thêm một module mới

Ví dụ thêm nghiệp vụ quản lý khách hàng, package `customer`:

1. Viết script tạo bảng / thủ tục: `scripts/db/<ddmmyyyy>_<số thứ tự>_<tên>.sql`, chạy bằng user `demo_dev`.
2. `customer/entity/Customer.java`: ánh xạ bảng.
3. `customer/repository/CustomerRepository.java` (extends `JpaRepository`). Cần truy vấn tự viết thì thêm
   `CustomerCustomRepository` + `impl/CustomerCustomRepositoryImpl`.
4. `customer/dto/`: request có ràng buộc validate, response.
5. `customer/service/CustomerService.java`: nghiệp vụ, `@Transactional`.
6. `customer/controller/CustomerController.java`: route `/api/customers`.
7. `src/test/java/com/viettel/erp/customer/service/CustomerServiceTest.java`: test cho service.
8. Chạy `.\mvnw.cmd test`, khởi động ứng dụng, gọi thử trên Swagger.

Lấy module `example` làm mẫu cho từng bước.
