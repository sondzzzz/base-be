package com.viettel.erp.inventory.controller;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.common.web.response.ResponseData;
import com.viettel.erp.common.web.response.ResponseDataConfiguration;
import com.viettel.erp.inventory.dto.WarehouseCreateRequest;
import com.viettel.erp.inventory.dto.WarehouseResponse;
import com.viettel.erp.inventory.dto.WarehouseSearchRequest;
import com.viettel.erp.inventory.dto.WarehouseUpdateRequest;
import com.viettel.erp.inventory.service.WarehouseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/warehouses")
@RequiredArgsConstructor
@Tag(name = "WarehouseController", description = "Quản lý danh mục kho")
public class WarehouseController {

    private final WarehouseService warehouseService;

    @Operation(summary = "Tạo kho mới")
    @PostMapping
    public ResponseEntity<ResponseData<WarehouseResponse>> create(@Valid @RequestBody WarehouseCreateRequest request) {
        return ResponseDataConfiguration.success(this.warehouseService.create(request));
    }

    @Operation(summary = "Xem chi tiết kho theo mã")
    @GetMapping("/{code}")
    public ResponseEntity<ResponseData<WarehouseResponse>> getByCode(@PathVariable String code) {
        return ResponseDataConfiguration.success(this.warehouseService.getByCode(code));
    }

    @Operation(summary = "Danh sách kho, lọc theo tên, trạng thái, có phân trang")
    @GetMapping
    public ResponseEntity<ResponseData<PageResponse<WarehouseResponse>>> search(
            @Valid @ParameterObject WarehouseSearchRequest request) {
        return ResponseDataConfiguration.success(this.warehouseService.search(request));
    }

    @Operation(summary = "Cập nhật thông tin kho (bắt buộc gửi kèm version)")
    @PutMapping("/{code}")
    public ResponseEntity<ResponseData<WarehouseResponse>> update(@PathVariable String code,
                                                                  @Valid @RequestBody WarehouseUpdateRequest request) {
        return ResponseDataConfiguration.success(this.warehouseService.update(code, request));
    }

    @Operation(summary = "Xóa mềm kho (chuyển trạng thái sang INACTIVE)")
    @DeleteMapping("/{code}")
    public ResponseEntity<ResponseData<Void>> softDelete(@PathVariable String code) {
        this.warehouseService.softDelete(code);
        return ResponseDataConfiguration.success(null);
    }
}
