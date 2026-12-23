package com.viettel.erp.inventory.repository;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.StockCardResponse;
import com.viettel.erp.inventory.dto.StockResponse;
import com.viettel.erp.inventory.dto.StockSearchRequest;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.entity.Warehouse;

import java.time.LocalDate;

/**
 * Truy vấn động tra cứu tồn kho và thẻ kho (dùng SQL window function).
 */
public interface StockCustomRepository {

    PageResponse<StockResponse> search(StockSearchRequest request);

    StockCardResponse getStockCard(Warehouse warehouse, Product product, LocalDate fromDate, LocalDate toDate);
}
