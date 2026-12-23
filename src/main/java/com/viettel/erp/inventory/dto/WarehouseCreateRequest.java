package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body tạo mới kho.
 */
@Getter
@Setter
public class WarehouseCreateRequest {

    @NotBlank(message = "Thiếu mã kho")
    @Size(max = 50, message = "Mã kho tối đa 50 ký tự")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã kho chỉ gồm chữ không dấu, số, gạch ngang, gạch dưới")
    private String warehouseCode;

    @NotBlank(message = "Thiếu tên kho")
    @Size(max = 200, message = "Tên kho tối đa 200 ký tự")
    private String name;

    @Size(max = 500, message = "Địa chỉ kho tối đa 500 ký tự")
    private String address;
}
