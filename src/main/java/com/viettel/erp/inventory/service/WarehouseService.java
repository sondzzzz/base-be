package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.constant.MasterStatus;
import com.viettel.erp.inventory.dto.WarehouseCreateRequest;
import com.viettel.erp.inventory.dto.WarehouseResponse;
import com.viettel.erp.inventory.dto.WarehouseSearchRequest;
import com.viettel.erp.inventory.dto.WarehouseUpdateRequest;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Nghiệp vụ danh mục kho: CRUD, xóa mềm, kiểm tra tồn kho và phiếu DRAFT trước khi ngừng hoạt động.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final StockRepository stockRepository;
    private final StockTransRepository stockTransRepository;

    @Transactional
    public WarehouseResponse create(WarehouseCreateRequest request) {
        String code = normalizeCode(request.getWarehouseCode());
        if (this.warehouseRepository.existsByWarehouseCode(code)) {
            throw new BusinessException("WAREHOUSE_CODE_EXISTS",
                    "Mã kho " + code + " đã tồn tại", HttpStatus.CONFLICT);
        }

        Warehouse warehouse = new Warehouse();
        warehouse.setWarehouseCode(code);
        warehouse.setName(request.getName().trim());
        warehouse.setAddress(trimToNull(request.getAddress()));
        warehouse.setStatus(MasterStatus.ACTIVE);
        warehouse.setCreatedDate(LocalDateTime.now());

        Warehouse saved = this.warehouseRepository.saveAndFlush(warehouse);
        log.info("Tạo kho warehouseId={} code={}", saved.getWarehouseId(), saved.getWarehouseCode());
        return WarehouseResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public WarehouseResponse getByCode(String code) {
        return WarehouseResponse.from(this.findOrThrow(code));
    }

    @Transactional(readOnly = true)
    public PageResponse<WarehouseResponse> search(WarehouseSearchRequest request) {
        if (request.getStatus() != null && !request.getStatus().isBlank()
                && !MasterStatus.isValid(request.getStatus().trim().toUpperCase())) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Trạng thái kho chỉ nhận ACTIVE hoặc INACTIVE", HttpStatus.BAD_REQUEST);
        }
        return this.warehouseRepository.search(request).map(WarehouseResponse::from);
    }

    @Transactional
    public WarehouseResponse update(String code, WarehouseUpdateRequest request) {
        Warehouse warehouse = this.findOrThrow(code);
        if (!Objects.equals(warehouse.getVersion(), request.getVersion())) {
            throw new BusinessException("WAREHOUSE_VERSION_CONFLICT",
                    "Kho " + warehouse.getWarehouseCode() + " đã được cập nhật bởi người khác, vui lòng tải lại",
                    HttpStatus.CONFLICT);
        }

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            String targetStatus = request.getStatus().trim().toUpperCase();
            if (!MasterStatus.isValid(targetStatus)) {
                throw new BusinessException("VALIDATION_ERROR",
                        "Trạng thái kho chỉ nhận ACTIVE hoặc INACTIVE", HttpStatus.BAD_REQUEST);
            }
            if (MasterStatus.INACTIVE.equals(targetStatus) && !MasterStatus.INACTIVE.equals(warehouse.getStatus())) {
                this.validateCanDeactivate(warehouse);
            }
            warehouse.setStatus(targetStatus);
        }

        warehouse.setName(request.getName().trim());
        warehouse.setAddress(trimToNull(request.getAddress()));
        warehouse.setUpdatedDate(LocalDateTime.now());

        Warehouse saved = this.warehouseRepository.saveAndFlush(warehouse);
        log.info("Cập nhật kho code={} version={}", saved.getWarehouseCode(), saved.getVersion());
        return WarehouseResponse.from(saved);
    }

    @Transactional
    public void softDelete(String code) {
        Warehouse warehouse = this.findOrThrow(code);
        if (MasterStatus.INACTIVE.equals(warehouse.getStatus())) {
            return;
        }
        this.validateCanDeactivate(warehouse);
        warehouse.setStatus(MasterStatus.INACTIVE);
        warehouse.setUpdatedDate(LocalDateTime.now());
        this.warehouseRepository.saveAndFlush(warehouse);
        log.info("Chuyển kho sang INACTIVE code={}", warehouse.getWarehouseCode());
    }

    public Warehouse findOrThrow(String code) {
        String normalized = normalizeCode(code);
        return this.warehouseRepository.findByWarehouseCode(normalized)
                .orElseThrow(() -> new BusinessException("WAREHOUSE_NOT_FOUND",
                        "Không tìm thấy kho có mã " + normalized, HttpStatus.NOT_FOUND));
    }

    private void validateCanDeactivate(Warehouse warehouse) {
        if (this.stockRepository.existsByWarehouseIdAndQuantityGreaterThan(warehouse.getWarehouseId(), 0L)) {
            throw new BusinessException("WAREHOUSE_HAS_STOCK",
                    "Không thể ngừng hoạt động kho " + warehouse.getWarehouseCode() + " vì vẫn còn tồn kho > 0",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
        if (this.stockTransRepository.existsDraftByWarehouseId(warehouse.getWarehouseId())) {
            throw new BusinessException("WAREHOUSE_HAS_DRAFT_TRANS",
                    "Không thể ngừng hoạt động kho " + warehouse.getWarehouseCode() + " vì vẫn còn phiếu nháp DRAFT",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
