package com.viettel.erp.inventory.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Thông tin sản phẩm thiếu tồn khi xác nhận phiếu xuất/chuyển hoặc hủy phiếu nhập/chuyển.
 */
@Getter
@AllArgsConstructor
public class InsufficientStockDTO {

    private final String productCode;
    private final Long requiredQuantity;
    private final Long availableQuantity;
}
