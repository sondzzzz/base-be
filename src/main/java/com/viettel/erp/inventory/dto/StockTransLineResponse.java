package com.viettel.erp.inventory.dto;

import lombok.Builder;
import lombok.Getter;

/**
 * Dòng chi tiết sản phẩm trong response phiếu kho.
 */
@Getter
@Builder
public class StockTransLineResponse {

    private final Long detailId;
    private final Long productId;
    private final String productCode;
    private final String productName;
    private final String unit;
    private final Long quantity;
}
