package com.viettel.erp.example.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Body của API thêm mặt hàng. Mỗi ràng buộc kèm message tiếng Việt: đó là câu client nhận được khi dữ liệu sai.
 */
@Getter
@Setter
public class ExampleItemCreateRequest {

    @NotBlank(message = "Thiếu mã mặt hàng")
    @Size(max = 50, message = "Mã mặt hàng tối đa 50 ký tự")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã mặt hàng chỉ gồm chữ không dấu, số, gạch ngang, gạch dưới")
    private String itemCode;

    @NotBlank(message = "Thiếu tên mặt hàng")
    @Size(max = 200, message = "Tên mặt hàng tối đa 200 ký tự")
    private String itemName;

    @NotNull(message = "Thiếu giá")
    @DecimalMin(value = "0", message = "Giá không được âm")
    private BigDecimal price;

    /** Để trống thì mặc định đang dùng (1). */
    @Min(value = 0, message = "Trạng thái chỉ nhận 0 hoặc 1")
    @Max(value = 1, message = "Trạng thái chỉ nhận 0 hoặc 1")
    private Integer status;
}
