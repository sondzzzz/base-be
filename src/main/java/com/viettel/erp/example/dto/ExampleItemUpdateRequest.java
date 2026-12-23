package com.viettel.erp.example.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Body của API sửa mặt hàng. Không có mã: mã mặt hàng không đổi được sau khi tạo.
 */
@Getter
@Setter
public class ExampleItemUpdateRequest {

    @NotBlank(message = "Thiếu tên mặt hàng")
    @Size(max = 200, message = "Tên mặt hàng tối đa 200 ký tự")
    private String itemName;

    @NotNull(message = "Thiếu giá")
    @DecimalMin(value = "0", message = "Giá không được âm")
    private BigDecimal price;

    /** Để trống thì giữ nguyên trạng thái hiện tại. */
    @Min(value = 0, message = "Trạng thái chỉ nhận 0 hoặc 1")
    @Max(value = 1, message = "Trạng thái chỉ nhận 0 hoặc 1")
    private Integer status;
}
