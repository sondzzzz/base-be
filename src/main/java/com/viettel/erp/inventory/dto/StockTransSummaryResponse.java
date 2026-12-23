package com.viettel.erp.inventory.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Dòng tóm tắt phiếu kho trong kết quả tra cứu danh sách.
 */
@Getter
@Builder
public class StockTransSummaryResponse {

    private final Long transId;
    private final String transCode;
    private final String transType;
    private final String warehouseCode;
    private final String toWarehouseCode;
    private final String status;
    private final String note;
    private final LocalDateTime createdDate;
    private final LocalDateTime confirmedDate;
    private final Long lineCount;
    private final Long totalQuantity;
}
