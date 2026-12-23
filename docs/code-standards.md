# Quy chuẩn code

Module `example` là mẫu cho mọi quy tắc dưới đây. Khi phân vân, mở module đó ra và làm theo.

## Đặt tên

| Thứ | Quy tắc | Ví dụ |
|---|---|---|
| Package | chữ thường, viết liền | `example`, `saleorder` |
| Lớp | PascalCase, hậu tố theo vai trò | `ExampleItemController`, `ExampleItemService`, `ExampleItemRepository` |
| Entity | danh từ số ít, không hậu tố | `ExampleItem` |
| DTO nhận từ client | `...Request` | `ExampleItemCreateRequest`, `ExampleItemSearchRequest` |
| DTO trả cho client | `...Response` | `ExampleItemResponse` |
| DTO chứa dòng kết quả thủ tục / query | `...DTO` | `ExampleItemStatDTO` |
| Hàm, biến | camelCase, hàm bắt đầu bằng động từ | `findOrThrow`, `itemCode` |
| Hằng số | `UPPER_SNAKE` | `ExampleItemStatus.ACTIVE` |
| Route | chữ thường, gạch ngang, danh từ số nhiều | `/api/example-items/{itemId}` |
| Bảng, cột, sequence, thủ tục mới | `UPPER_SNAKE`, có tiền tố của module | `EXAMPLE_ITEM`, `ITEM_CODE`, `EXAMPLE_ITEM_SEQ`, `EXAMPLE_ITEM_STAT_BY_STATUS` |
| Key cấu hình | chữ thường, gạch ngang | `base-service.security.default-access` |

Ngôn ngữ:

- **Tiếng Anh** cho mọi thứ code đọc: tên lớp, hàm, biến, package, route, key cấu hình, bảng, cột, mã lỗi.
- **Tiếng Việt** cho thứ người đọc: message lỗi trả cho người dùng, log, javadoc, comment, tài liệu.

## Định dạng

- Thụt lề 4 dấu cách, file UTF-8, dòng tối đa 130 ký tự (`.editorconfig` đã khai báo, IntelliJ tự áp dụng).
- Trước khi commit: `Ctrl+Alt+L` (reformat) và `Ctrl+Alt+O` (optimize imports) trên file đã sửa.
- Truy cập field và hàm của chính lớp qua `this.` (`this.exampleItemRepository.save(item)`).
- Không dùng import dấu sao (`import java.util.*`).
- Không để lại code bị comment, `System.out.println`, `e.printStackTrace()`.

## Controller

- `@RestController` + `@RequestMapping("/api/<tên-số-nhiều>")`. Mỗi hàm có `@Operation(summary = "...")` để hiện
  trên Swagger.
- Kiểu trả về luôn là `ResponseEntity<ResponseData<T>>`, tạo bằng `ResponseDataConfiguration.success(...)`.
- Body dùng `@Valid @RequestBody XxxRequest`. Nhiều tham số query thì gom vào một lớp request và đánh dấu
  `@Valid @ParameterObject`.
- Không trả entity ra ngoài: đổi sang `...Response` ở tầng service.
- Không có logic nghiệp vụ, không gọi repository, không try-catch.

| Việc | HTTP method | Route |
|---|---|---|
| Tìm kiếm / danh sách | GET | `/api/example-items` |
| Chi tiết | GET | `/api/example-items/{itemId}` |
| Thêm | POST | `/api/example-items` |
| Sửa | PUT | `/api/example-items/{itemId}` |
| Xoá | DELETE | `/api/example-items/{itemId}` |

## Service

- Lớp `@Service` viết thẳng, không tạo interface khi chỉ có một hiện thực.
- Inject bằng constructor: field `private final` + `@RequiredArgsConstructor`. Không dùng `@Autowired` trên field.
- Hàm ghi dữ liệu đánh dấu `@Transactional`; hàm chỉ đọc đánh dấu `@Transactional(readOnly = true)`.
  Transaction chỉ mở ở tầng service.
- Hàm `@Transactional` phải được gọi từ lớp khác: gọi nội bộ (`this.create(...)` từ một hàm không có
  `@Transactional`) thì transaction không được mở.
- Cần username hoặc role của người đang gọi: inject `UserContext`. Không đọc `SecurityContextHolder` trong code
  nghiệp vụ.
- Các cột audit (`CREATED_USER`, `CREATED_DATE`, `UPDATED_USER`, `UPDATED_DATE`) do service gán, không nhận từ client.

## Repository

- Truy vấn đơn giản trên một bảng: `JpaRepository`.
- Truy vấn động hoặc gọi thủ tục: `XxxCustomRepository` + `impl/XxxCustomRepositoryImpl` (xem
  [project-structure.md](project-structure.md)).
- Giá trị luôn truyền qua tham số (`:keyword`, `?`). **Không cộng chuỗi giá trị vào câu SQL.**
- JDBC: lấy connection bằng `DataSourceUtils.getConnection(dataSource)` và trả bằng
  `DataSourceUtils.releaseConnection(...)` trong `finally`; statement và result set đóng bằng try-with-resources.
  Không gọi `connection.commit()` / `rollback()` / `close()`: transaction do tầng service quản lý.
- Danh sách có thể lớn thì bắt buộc phân trang (`PageResponse`), giới hạn `size` tối đa trên request.

## Entity và DTO

- Entity: `@Getter @Setter @NoArgsConstructor`. Không dùng `@Data` cho entity.
- Mỗi field có `@Column(name = "...")` ghi rõ tên cột.
- Khoá chính sinh từ sequence Oracle: `@GeneratedValue` + `@SequenceGenerator(allocationSize = 1)`.
- Tiền dùng `BigDecimal`, không dùng `double`. Ngày giờ dùng `LocalDateTime`.
- Request: mỗi ràng buộc (`@NotBlank`, `@Size`, `@Min`...) kèm `message` tiếng Việt, vì đó là câu người dùng nhận
  được.
- Tách request thêm và request sửa khi hai bên khác trường (`ExampleItemCreateRequest`, `ExampleItemUpdateRequest`).

## Lỗi và response

- Lỗi nghiệp vụ: `throw new BusinessException("<MÃ_LỖI>", "<câu tiếng Việt cho người dùng>")`. Mặc định HTTP 400;
  không tìm thấy dữ liệu thì truyền thêm `HttpStatus.NOT_FOUND`.
- Mã lỗi là chuỗi `UPPER_SNAKE` mô tả được lỗi, bắt đầu bằng tên đối tượng: `EXAMPLE_ITEM_NOT_FOUND`,
  `EXAMPLE_ITEM_CODE_EXISTS`. Không dùng mã số.
- Không bắt exception rồi bỏ qua. Không bắt `Exception` chung chung để trả message: `GlobalExceptionHandler` đã lo
  phần đó, và lỗi không lường trước chỉ trả cho client câu chung, chi tiết nằm trong log.
- Mã lỗi dùng sẵn của hệ thống:

| Mã | HTTP | Khi nào |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Body / tham số sai ràng buộc, sai kiểu, thiếu |
| `UNAUTHENTICATED` | 401 | Thiếu token, token sai hoặc hết hạn |
| `FORBIDDEN` | 403 | Không đủ quyền (`@PreAuthorize`) |
| `NOT_FOUND` | 404 | Sai đường dẫn |
| `METHOD_NOT_ALLOWED` | 405 | Sai HTTP method |
| `DB_ERROR` | 500 | Gọi thủ tục / SQL lỗi |
| `INTERNAL_ERROR` | 500 | Lỗi chưa lường trước |

## Phân quyền

- Theo URL: khai báo trong `base-config-security-rules.yml`. Mặc định mọi API cần token hợp lệ.
- Theo hàm: `@PreAuthorize("hasRole('<role>')")` trên hàm controller. `<role>` là role của client
  `keycloak.resource` trên Keycloak, không có tiền tố `ROLE_`.

## Log

- Dùng `@Slf4j` và `log.info / warn / error`, tham số truyền qua `{}`: `log.info("Thêm mặt hàng itemId={}", id)`.
- `info`: sự kiện ghi dữ liệu (thêm / sửa / xoá) kèm id. `warn`: dữ liệu vào sai. `error`: lỗi hệ thống, luôn kèm
  exception ở tham số cuối (`log.error("...", ex)`).
- Không log mật khẩu, token, dữ liệu cá nhân của khách hàng.

## Cấu hình và bảo mật

- Không viết cứng URL, tài khoản, mật khẩu trong code. Đặt trong file `base-config-*`, đọc bằng
  `@ConfigurationProperties` hoặc `@Value`.
- Mật khẩu và thông tin kết nối thật chỉ nằm trong `base-config-local.properties` (không commit).

## Database

- Mỗi thay đổi cấu trúc (bảng, cột, sequence, thủ tục) là một file trong `scripts/db/`, tên
  `<ddmmyyyy>_<số thứ tự trong ngày>_<mô tả>.sql`. Không sửa file script đã chạy: viết file mới.
- Bảng mới có khoá chính, `COMMENT` cho bảng và cột có giá trị quy ước, đủ bốn cột audit.

## Test

- Service có nghiệp vụ thì có test đơn vị ở `src/test/java/<cùng package>/XxxServiceTest.java`, dùng Mockito giả
  lập repository và `UserContext` (mẫu: `ExampleItemServiceTest`).
- Tên hàm test nói rõ tình huống và kết quả: `create_maDaTonTai_nemLoiVaKhongLuu`.
- Mỗi nhánh nghiệp vụ (thành công, từng loại lỗi) có ít nhất một test.
- `.\mvnw.cmd test` phải qua trước khi commit.

## Git

- Không commit thẳng vào nhánh chính. Mỗi việc một nhánh `work/<mô-tả-ngắn>`, xong thì tạo merge request.
- Một commit một việc, message tiếng Việt theo dạng `<loại>(<module>): <việc đã làm>`:
  `feat(example): thêm api thống kê mặt hàng theo trạng thái`. Loại: `feat`, `fix`, `refactor`, `docs`, `test`.
- Không commit `target/`, `.idea/`, `base-config-local.properties`.

## Checklist trước khi tạo merge request

- [ ] Build và test qua: `.\mvnw.cmd test`.
- [ ] Đã tự gọi thử API trên Swagger: trường hợp thành công và các trường hợp lỗi.
- [ ] Đã reformat và optimize imports.
- [ ] Không còn code bị comment, `System.out`, giá trị viết cứng.
- [ ] Có script DB cho mọi thay đổi cấu trúc.
- [ ] Không có mật khẩu / token trong code, config và log.
