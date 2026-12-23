package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

/**
 * Một dòng sản phẩm trong yêu cầu tạo/sửa phiếu kho.
 */
@Getter
@Setter
public class StockTransLineRequest {

    @NotBlank(message = "Thiếu mã sản phẩm")
    private String productCode;

    @NotNull(message = "Thiếu số lượng")
    @Min(value = 1, message = "Số lượng phải lớn hơn 0")
    private Long quantity;
}
