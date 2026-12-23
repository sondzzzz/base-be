package com.viettel.erp.inventory.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;

/**
 * Kết quả tra cứu thẻ kho theo kho, sản phẩm và khoảng ngày.
 */
@Getter
@Builder
public class StockCardResponse {

    private final String warehouseCode;
    private final String warehouseName;
    private final String productCode;
    private final String productName;
    private final String unit;
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final Long openingBalance;
    private final List<StockCardItemDTO> items;
    private final Long closingBalance;
}
