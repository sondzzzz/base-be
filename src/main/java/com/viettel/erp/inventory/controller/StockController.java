package com.viettel.erp.inventory.controller;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.common.web.response.ResponseData;
import com.viettel.erp.common.web.response.ResponseDataConfiguration;
import com.viettel.erp.inventory.dto.StockCardRequest;
import com.viettel.erp.inventory.dto.StockCardResponse;
import com.viettel.erp.inventory.dto.StockResponse;
import com.viettel.erp.inventory.dto.StockSearchRequest;
import com.viettel.erp.inventory.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stocks")
@RequiredArgsConstructor
@Tag(name = "StockController", description = "Tra cứu tồn kho hiện tại và thẻ kho")
public class StockController {

    private final StockService stockService;

    @Operation(summary = "Tra cứu tồn kho hiện tại theo kho và sản phẩm (mặc định chỉ lấy tồn > 0)")
    @GetMapping
    public ResponseEntity<ResponseData<PageResponse<StockResponse>>> search(
            @Valid @ParameterObject StockSearchRequest request) {
        return ResponseDataConfiguration.success(this.stockService.search(request));
    }

    @Operation(summary = "Tra cứu thẻ kho theo kho, sản phẩm và khoảng ngày (tối đa 3 tháng)")
    @GetMapping("/card")
    public ResponseEntity<ResponseData<StockCardResponse>> getStockCard(
            @Valid @ParameterObject StockCardRequest request) {
        return ResponseDataConfiguration.success(this.stockService.getStockCard(request));
    }
}
