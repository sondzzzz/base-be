package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.StockCardRequest;
import com.viettel.erp.inventory.dto.StockCardResponse;
import com.viettel.erp.inventory.dto.StockResponse;
import com.viettel.erp.inventory.dto.StockSearchRequest;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.StockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nghiệp vụ tra cứu tồn kho hiện tại và thẻ kho.
 */
@Service
@RequiredArgsConstructor
public class StockService {

    private final StockRepository stockRepository;
    private final WarehouseService warehouseService;
    private final ProductService productService;

    @Transactional(readOnly = true)
    public PageResponse<StockResponse> search(StockSearchRequest request) {
        return this.stockRepository.search(request);
    }

    @Transactional(readOnly = true)
    public StockCardResponse getStockCard(StockCardRequest request) {
        if (request.getFromDate().isAfter(request.getToDate())) {
            throw new BusinessException("VALIDATION_ERROR",
                    "fromDate không được lớn hơn toDate", HttpStatus.BAD_REQUEST);
        }
        if (request.getToDate().isAfter(request.getFromDate().plusMonths(3))) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Khoảng thời gian tra cứu thẻ kho tối đa 3 tháng", HttpStatus.BAD_REQUEST);
        }

        Warehouse warehouse = this.warehouseService.findOrThrow(request.getWarehouseCode());
        Product product = this.productService.findOrThrow(request.getProductCode());
        return this.stockRepository.getStockCard(warehouse, product, request.getFromDate(), request.getToDate());
    }
}
