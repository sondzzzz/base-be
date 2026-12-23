package com.viettel.erp.inventory.dto;

import com.viettel.erp.inventory.entity.Warehouse;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Dữ liệu kho trả về client.
 */
@Getter
@Builder
public class WarehouseResponse {

    private final Long warehouseId;
    private final String warehouseCode;
    private final String name;
    private final String address;
    private final String status;
    private final Long version;
    private final LocalDateTime createdDate;
    private final LocalDateTime updatedDate;

    public static WarehouseResponse from(Warehouse warehouse) {
        return WarehouseResponse.builder()
                .warehouseId(warehouse.getWarehouseId())
                .warehouseCode(warehouse.getWarehouseCode())
                .name(warehouse.getName())
                .address(warehouse.getAddress())
                .status(warehouse.getStatus())
                .version(warehouse.getVersion())
                .createdDate(warehouse.getCreatedDate())
                .updatedDate(warehouse.getUpdatedDate())
                .build();
    }
}
