package com.viettel.erp.inventory.controller;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.common.web.response.ResponseData;
import com.viettel.erp.common.web.response.ResponseDataConfiguration;
import com.viettel.erp.inventory.dto.StockTransCreateRequest;
import com.viettel.erp.inventory.dto.StockTransResponse;
import com.viettel.erp.inventory.dto.StockTransSearchRequest;
import com.viettel.erp.inventory.dto.StockTransSummaryResponse;
import com.viettel.erp.inventory.dto.StockTransUpdateRequest;
import com.viettel.erp.inventory.service.StockTransConfirmService;
import com.viettel.erp.inventory.service.StockTransService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stock-trans")
@RequiredArgsConstructor
@Tag(name = "StockTransController", description = "Phiếu nhập / xuất / chuyển kho")
public class StockTransController {

    private final StockTransService stockTransService;
    private final StockTransConfirmService stockTransConfirmService;

    @Operation(summary = "Tạo phiếu nháp (DRAFT) kèm danh sách dòng sản phẩm")
    @PostMapping
    public ResponseEntity<ResponseData<StockTransResponse>> create(@Valid @RequestBody StockTransCreateRequest request) {
        return ResponseDataConfiguration.success(this.stockTransService.create(request));
    }

    @Operation(summary = "Sửa phiếu nháp DRAFT (thay toàn bộ danh sách dòng)")
    @PutMapping("/{code}")
    public ResponseEntity<ResponseData<StockTransResponse>> update(@PathVariable String code,
                                                                   @Valid @RequestBody StockTransUpdateRequest request) {
        return ResponseDataConfiguration.success(this.stockTransService.update(code, request));
    }

    @Operation(summary = "Xác nhận phiếu và cập nhật tồn kho")
    @PostMapping("/{code}/confirm")
    public ResponseEntity<ResponseData<StockTransResponse>> confirm(@PathVariable String code) {
        return ResponseDataConfiguration.success(this.stockTransConfirmService.confirm(code));
    }

    @Operation(summary = "Hủy phiếu (hoàn tồn kho nếu phiếu đã CONFIRMED)")
    @PostMapping("/{code}/cancel")
    public ResponseEntity<ResponseData<StockTransResponse>> cancel(@PathVariable String code) {
        return ResponseDataConfiguration.success(this.stockTransService.cancel(code));
    }

    @Operation(summary = "Xem chi tiết phiếu kèm các dòng sản phẩm")
    @GetMapping("/{code}")
    public ResponseEntity<ResponseData<StockTransResponse>> getByCode(@PathVariable String code) {
        return ResponseDataConfiguration.success(this.stockTransService.getByCode(code));
    }

    @Operation(summary = "Tra cứu danh sách phiếu theo khoảng ngày (≤ 31 ngày), loại, trạng thái, kho, SP")
    @GetMapping
    public ResponseEntity<ResponseData<PageResponse<StockTransSummaryResponse>>> search(
            @Valid @ParameterObject StockTransSearchRequest request) {
        return ResponseDataConfiguration.success(this.stockTransService.search(request));
    }
}
