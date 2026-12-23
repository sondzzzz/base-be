package com.viettel.erp.inventory.repository;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.WarehouseSearchRequest;
import com.viettel.erp.inventory.entity.Warehouse;

/**
 * Truy vấn động trên bảng {@code WAREHOUSE}.
 */
public interface WarehouseCustomRepository {

    PageResponse<Warehouse> search(WarehouseSearchRequest request);
}
