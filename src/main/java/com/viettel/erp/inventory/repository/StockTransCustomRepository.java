package com.viettel.erp.inventory.repository;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.StockTransSearchRequest;
import com.viettel.erp.inventory.dto.StockTransSummaryResponse;

/**
 * Truy vấn động danh sách phiếu kho kèm số dòng và tổng số lượng.
 */
public interface StockTransCustomRepository {

    PageResponse<StockTransSummaryResponse> search(StockTransSearchRequest request);
}
