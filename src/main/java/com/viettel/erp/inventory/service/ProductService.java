package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.constant.MasterStatus;
import com.viettel.erp.inventory.dto.ProductCreateRequest;
import com.viettel.erp.inventory.dto.ProductResponse;
import com.viettel.erp.inventory.dto.ProductSearchRequest;
import com.viettel.erp.inventory.dto.ProductUpdateRequest;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Nghiệp vụ danh mục sản phẩm: CRUD, xóa mềm, kiểm tra tồn kho và phiếu DRAFT trước khi ngừng hoạt động.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final StockTransDetailRepository stockTransDetailRepository;

    @Transactional
    public ProductResponse create(ProductCreateRequest request) {
        String code = normalizeCode(request.getProductCode());
        if (this.productRepository.existsByProductCode(code)) {
            throw new BusinessException("PRODUCT_CODE_EXISTS",
                    "Mã sản phẩm " + code + " đã tồn tại", HttpStatus.CONFLICT);
        }

        Product product = new Product();
        product.setProductCode(code);
        product.setName(request.getName().trim());
        product.setUnit(request.getUnit().trim());
        product.setStatus(MasterStatus.ACTIVE);
        product.setCreatedDate(LocalDateTime.now());

        Product saved = this.productRepository.saveAndFlush(product);
        log.info("Tạo sản phẩm productId={} code={}", saved.getProductId(), saved.getProductCode());
        return ProductResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ProductResponse getByCode(String code) {
        return ProductResponse.from(this.findOrThrow(code));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(ProductSearchRequest request) {
        if (request.getStatus() != null && !request.getStatus().isBlank()
                && !MasterStatus.isValid(request.getStatus().trim().toUpperCase())) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Trạng thái sản phẩm chỉ nhận ACTIVE hoặc INACTIVE", HttpStatus.BAD_REQUEST);
        }
        return this.productRepository.search(request).map(ProductResponse::from);
    }

    @Transactional
    public ProductResponse update(String code, ProductUpdateRequest request) {
        Product product = this.findOrThrow(code);
        if (!Objects.equals(product.getVersion(), request.getVersion())) {
            throw new BusinessException("PRODUCT_VERSION_CONFLICT",
                    "Sản phẩm " + product.getProductCode() + " đã được cập nhật bởi người khác, vui lòng tải lại",
                    HttpStatus.CONFLICT);
        }

        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            String targetStatus = request.getStatus().trim().toUpperCase();
            if (!MasterStatus.isValid(targetStatus)) {
                throw new BusinessException("VALIDATION_ERROR",
                        "Trạng thái sản phẩm chỉ nhận ACTIVE hoặc INACTIVE", HttpStatus.BAD_REQUEST);
            }
            if (MasterStatus.INACTIVE.equals(targetStatus) && !MasterStatus.INACTIVE.equals(product.getStatus())) {
                this.validateCanDeactivate(product);
            }
            product.setStatus(targetStatus);
        }

        product.setName(request.getName().trim());
        product.setUnit(request.getUnit().trim());
        product.setUpdatedDate(LocalDateTime.now());

        Product saved = this.productRepository.saveAndFlush(product);
        log.info("Cập nhật sản phẩm code={} version={}", saved.getProductCode(), saved.getVersion());
        return ProductResponse.from(saved);
    }

    @Transactional
    public void softDelete(String code) {
        Product product = this.findOrThrow(code);
        if (MasterStatus.INACTIVE.equals(product.getStatus())) {
            return;
        }
        this.validateCanDeactivate(product);
        product.setStatus(MasterStatus.INACTIVE);
        product.setUpdatedDate(LocalDateTime.now());
        this.productRepository.saveAndFlush(product);
        log.info("Chuyển sản phẩm sang INACTIVE code={}", product.getProductCode());
    }

    public Product findOrThrow(String code) {
        String normalized = normalizeCode(code);
        return this.productRepository.findByProductCode(normalized)
                .orElseThrow(() -> new BusinessException("PRODUCT_NOT_FOUND",
                        "Không tìm thấy sản phẩm có mã " + normalized, HttpStatus.NOT_FOUND));
    }

    private void validateCanDeactivate(Product product) {
        if (this.stockRepository.existsByProductIdAndQuantityGreaterThan(product.getProductId(), 0L)) {
            throw new BusinessException("PRODUCT_HAS_STOCK",
                    "Không thể ngừng hoạt động sản phẩm " + product.getProductCode() + " vì vẫn còn tồn kho > 0",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
        if (this.stockTransDetailRepository.existsDraftByProductId(product.getProductId())) {
            throw new BusinessException("PRODUCT_HAS_DRAFT_TRANS",
                    "Không thể ngừng hoạt động sản phẩm " + product.getProductCode() + " vì vẫn còn phiếu nháp DRAFT",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }
}
