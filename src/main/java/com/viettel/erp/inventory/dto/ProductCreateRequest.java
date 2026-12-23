package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body tạo mới sản phẩm.
 */
@Getter
@Setter
public class ProductCreateRequest {

    @NotBlank(message = "Thiếu mã sản phẩm")
    @Size(max = 50, message = "Mã sản phẩm tối đa 50 ký tự")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã sản phẩm chỉ gồm chữ không dấu, số, gạch ngang, gạch dưới")
    private String productCode;

    @NotBlank(message = "Thiếu tên sản phẩm")
    @Size(max = 200, message = "Tên sản phẩm tối đa 200 ký tự")
    private String name;

    @NotBlank(message = "Thiếu đơn vị tính")
    @Size(max = 50, message = "Đơn vị tính tối đa 50 ký tự")
    private String unit;
}
