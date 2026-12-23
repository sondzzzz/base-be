package com.viettel.erp.inventory.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Dữ liệu chi tiết phiếu kho kèm danh sách dòng sản phẩm.
 */
@Getter
@Builder
public class StockTransResponse {

    private final Long transId;
    private final String transCode;
    private final String transType;
    private final Long warehouseId;
    private final String warehouseCode;
    private final String warehouseName;
    private final Long toWarehouseId;
    private final String toWarehouseCode;
    private final String toWarehouseName;
    private final String status;
    private final String note;
    private final LocalDateTime createdDate;
    private final LocalDateTime confirmedDate;
    private final Long version;
    private final List<StockTransLineResponse> lines;
}
