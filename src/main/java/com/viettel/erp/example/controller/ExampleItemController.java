package com.viettel.erp.example.controller;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.common.web.response.ResponseData;
import com.viettel.erp.common.web.response.ResponseDataConfiguration;
import com.viettel.erp.example.dto.ExampleItemCreateRequest;
import com.viettel.erp.example.dto.ExampleItemResponse;
import com.viettel.erp.example.dto.ExampleItemSearchRequest;
import com.viettel.erp.example.dto.ExampleItemStatDTO;
import com.viettel.erp.example.dto.ExampleItemUpdateRequest;
import com.viettel.erp.example.service.ExampleItemService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API mẫu: controller → service → repository (JPA + custom).
 * Controller chỉ nhận tham số, gọi service và bọc kết quả bằng {@link ResponseDataConfiguration#success(Object)}.
 */
@RestController
@RequestMapping("/api/example-items")
@RequiredArgsConstructor
@Tag(name = "ExampleItemController", description = "Mặt hàng mẫu")
public class ExampleItemController {

    private final ExampleItemService exampleItemService;

    @Operation(summary = "Tìm kiếm mặt hàng theo từ khoá, trạng thái (có phân trang)")
    @GetMapping
    public ResponseEntity<ResponseData<PageResponse<ExampleItemResponse>>> search(
            @Valid @ParameterObject ExampleItemSearchRequest request) {
        return ResponseDataConfiguration.success(this.exampleItemService.search(request));
    }

    @Operation(summary = "Thống kê số lượng và tổng giá theo trạng thái (gọi thủ tục)")
    @GetMapping("/stats")
    public ResponseEntity<ResponseData<List<ExampleItemStatDTO>>> statByStatus(
            @RequestParam(required = false) Integer status) {
        return ResponseDataConfiguration.success(this.exampleItemService.statByStatus(status));
    }

    @Operation(summary = "Lấy chi tiết mặt hàng theo id")
    @GetMapping("/{itemId}")
    public ResponseEntity<ResponseData<ExampleItemResponse>> getById(@PathVariable Long itemId) {
        return ResponseDataConfiguration.success(this.exampleItemService.getById(itemId));
    }

    @Operation(summary = "Thêm mặt hàng")
    @PostMapping
    public ResponseEntity<ResponseData<ExampleItemResponse>> create(@Valid @RequestBody ExampleItemCreateRequest request) {
        return ResponseDataConfiguration.success(this.exampleItemService.create(request));
    }

    @Operation(summary = "Sửa tên, giá, trạng thái của mặt hàng (không đổi được mã)")
    @PutMapping("/{itemId}")
    public ResponseEntity<ResponseData<ExampleItemResponse>> update(@PathVariable Long itemId,
                                                                    @Valid @RequestBody ExampleItemUpdateRequest request) {
        return ResponseDataConfiguration.success(this.exampleItemService.update(itemId, request));
    }

    @Operation(summary = "Xoá mặt hàng")
    @DeleteMapping("/{itemId}")
    public ResponseEntity<ResponseData<Void>> delete(@PathVariable Long itemId) {
        this.exampleItemService.delete(itemId);
        return ResponseDataConfiguration.success(null);
    }
}
