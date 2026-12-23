package com.viettel.erp.inventory.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Dữ liệu tồn kho hiện tại trả về client.
 */
@Getter
@Builder
public class StockResponse {

    private final Long stockId;
    private final Long warehouseId;
    private final String warehouseCode;
    private final String warehouseName;
    private final Long productId;
    private final String productCode;
    private final String productName;
    private final String unit;
    private final Long quantity;
    private final Long version;
    private final LocalDateTime updatedDate;
}
