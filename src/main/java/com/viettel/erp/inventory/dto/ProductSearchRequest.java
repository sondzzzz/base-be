package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * Tham số tìm kiếm sản phẩm.
 */
@Getter
@Setter
public class ProductSearchRequest {

    private String name;

    private String status;

    @Min(value = 0, message = "Tham số page không được âm")
    private int page = 0;

    @Min(value = 1, message = "Tham số size tối thiểu là 1")
    @Max(value = 100, message = "Tham số size tối đa là 100")
    private int size = 20;
}
