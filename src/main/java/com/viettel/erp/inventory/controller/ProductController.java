package com.viettel.erp.inventory.controller;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.common.web.response.ResponseData;
import com.viettel.erp.common.web.response.ResponseDataConfiguration;
import com.viettel.erp.inventory.dto.ProductCreateRequest;
import com.viettel.erp.inventory.dto.ProductResponse;
import com.viettel.erp.inventory.dto.ProductSearchRequest;
import com.viettel.erp.inventory.dto.ProductUpdateRequest;
import com.viettel.erp.inventory.service.ProductService;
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
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Tag(name = "ProductController", description = "Quản lý danh mục sản phẩm")
public class ProductController {

    private final ProductService productService;

    @Operation(summary = "Tạo sản phẩm mới")
    @PostMapping
    public ResponseEntity<ResponseData<ProductResponse>> create(@Valid @RequestBody ProductCreateRequest request) {
        return ResponseDataConfiguration.success(this.productService.create(request));
    }

    @Operation(summary = "Xem chi tiết sản phẩm theo mã")
    @GetMapping("/{code}")
    public ResponseEntity<ResponseData<ProductResponse>> getByCode(@PathVariable String code) {
        return ResponseDataConfiguration.success(this.productService.getByCode(code));
    }

    @Operation(summary = "Danh sách sản phẩm, lọc theo tên, trạng thái, có phân trang")
    @GetMapping
    public ResponseEntity<ResponseData<PageResponse<ProductResponse>>> search(
            @Valid @ParameterObject ProductSearchRequest request) {
        return ResponseDataConfiguration.success(this.productService.search(request));
    }

    @Operation(summary = "Cập nhật thông tin sản phẩm (bắt buộc gửi kèm version)")
    @PutMapping("/{code}")
    public ResponseEntity<ResponseData<ProductResponse>> update(@PathVariable String code,
                                                                @Valid @RequestBody ProductUpdateRequest request) {
        return ResponseDataConfiguration.success(this.productService.update(code, request));
    }

    @Operation(summary = "Xóa mềm sản phẩm (chuyển trạng thái sang INACTIVE)")
    @DeleteMapping("/{code}")
    public ResponseEntity<ResponseData<Void>> softDelete(@PathVariable String code) {
        this.productService.softDelete(code);
        return ResponseDataConfiguration.success(null);
    }
}
