package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * Tham số tra cứu tồn kho hiện tại.
 */
@Getter
@Setter
public class StockSearchRequest {

    private String warehouseCode;

    private String productCode;

    /** Mặc định chỉ lấy tồn > 0 theo yêu cầu đề bài. */
    private boolean onlyPositive = true;

    @Min(value = 0, message = "Tham số page không được âm")
    private int page = 0;

    @Min(value = 1, message = "Tham số size tối thiểu là 1")
    @Max(value = 100, message = "Tham số size tối đa là 100")
    private int size = 20;
}
