package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.constant.MasterStatus;
import com.viettel.erp.inventory.constant.StockTransStatus;
import com.viettel.erp.inventory.constant.StockTransType;
import com.viettel.erp.inventory.dto.InsufficientStockDTO;
import com.viettel.erp.inventory.dto.StockTransCreateRequest;
import com.viettel.erp.inventory.dto.StockTransLineRequest;
import com.viettel.erp.inventory.dto.StockTransResponse;
import com.viettel.erp.inventory.dto.StockTransSearchRequest;
import com.viettel.erp.inventory.dto.StockTransSummaryResponse;
import com.viettel.erp.inventory.dto.StockTransUpdateRequest;
import com.viettel.erp.inventory.entity.Product;
import com.viettel.erp.inventory.entity.Stock;
import com.viettel.erp.inventory.entity.StockTrans;
import com.viettel.erp.inventory.entity.StockTransDetail;
import com.viettel.erp.inventory.entity.Warehouse;
import com.viettel.erp.inventory.repository.ProductRepository;
import com.viettel.erp.inventory.repository.StockRepository;
import com.viettel.erp.inventory.repository.StockTransDetailRepository;
import com.viettel.erp.inventory.repository.StockTransRepository;
import com.viettel.erp.inventory.repository.WarehouseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Nghiệp vụ lập, sửa, hủy và tra cứu phiếu kho (IMPORT, EXPORT, TRANSFER).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockTransService {

    private static final DateTimeFormatter CODE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final StockTransRepository stockTransRepository;
    private final StockTransDetailRepository stockTransDetailRepository;
    private final StockRepository stockRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;
    private final StockTransConfirmTxExecutor txExecutor;

    @Transactional
    public StockTransResponse create(StockTransCreateRequest request) {
        String transType = this.validateAndNormalizeType(request.getTransType());
        Warehouse sourceWh = this.requireActiveWarehouse(request.getWarehouseCode(), "kho nguồn");
        Warehouse destWh = this.resolveDestWarehouse(transType, sourceWh, request.getToWarehouseCode());
        Map<String, Product> productsByCode = this.validateAndResolveLines(request.getLines());

        String transCode = StringUtils.isNotBlank(request.getTransCode())
                ? StockTransConfirmTxExecutor.normalizeCode(request.getTransCode())
                : this.generateTransCode(transType);
        if (this.stockTransRepository.existsByTransCode(transCode)) {
            throw new BusinessException("STOCK_TRANS_CODE_EXISTS",
                    "Mã phiếu " + transCode + " đã tồn tại", HttpStatus.CONFLICT);
        }

        StockTrans trans = new StockTrans();
        trans.setTransCode(transCode);
        trans.setTransType(transType);
        trans.setWarehouseId(sourceWh.getWarehouseId());
        trans.setToWarehouseId(destWh != null ? destWh.getWarehouseId() : null);
        trans.setStatus(StockTransStatus.DRAFT);
        trans.setNote(trimToNull(request.getNote()));
        trans.setCreatedDate(LocalDateTime.now());

        StockTrans savedTrans = this.stockTransRepository.saveAndFlush(trans);
        List<StockTransDetail> savedDetails = this.saveDetails(savedTrans.getTransId(), request.getLines(), productsByCode);
        Map<Long, Product> productsById = this.indexById(productsByCode);

        log.info("Tạo phiếu DRAFT transCode={} type={} warehouse={}",
                savedTrans.getTransCode(), transType, sourceWh.getWarehouseCode());
        return this.txExecutor.buildResponse(savedTrans, savedDetails, productsById);
    }

    @Transactional
    public StockTransResponse update(String transCode, StockTransUpdateRequest request) {
        String normalized = StockTransConfirmTxExecutor.normalizeCode(transCode);
        StockTrans trans = this.stockTransRepository.findByTransCodeForUpdate(normalized)
                .orElseThrow(() -> new BusinessException("STOCK_TRANS_NOT_FOUND",
                        "Không tìm thấy phiếu " + normalized, HttpStatus.NOT_FOUND));

        if (!StockTransStatus.DRAFT.equals(trans.getStatus())) {
            throw new BusinessException("INVALID_STOCK_TRANS_STATUS",
                    "Chỉ được sửa phiếu khi đang ở trạng thái DRAFT (hiện tại: " + trans.getStatus() + ")",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
        if (request.getVersion() != null && !Objects.equals(trans.getVersion(), request.getVersion())) {
            throw new BusinessException("STOCK_TRANS_VERSION_CONFLICT",
                    "Phiếu " + normalized + " đã được người khác cập nhật, vui lòng tải lại",
                    HttpStatus.CONFLICT);
        }

        String transType = this.validateAndNormalizeType(request.getTransType());
        Warehouse sourceWh = this.requireActiveWarehouse(request.getWarehouseCode(), "kho nguồn");
        Warehouse destWh = this.resolveDestWarehouse(transType, sourceWh, request.getToWarehouseCode());
        Map<String, Product> productsByCode = this.validateAndResolveLines(request.getLines());

        trans.setTransType(transType);
        trans.setWarehouseId(sourceWh.getWarehouseId());
        trans.setToWarehouseId(destWh != null ? destWh.getWarehouseId() : null);
        trans.setNote(trimToNull(request.getNote()));
        StockTrans savedTrans = this.stockTransRepository.saveAndFlush(trans);

        this.stockTransDetailRepository.deleteByTransId(savedTrans.getTransId());
        this.stockTransDetailRepository.flush();
        List<StockTransDetail> savedDetails = this.saveDetails(savedTrans.getTransId(), request.getLines(), productsByCode);

        log.info("Cập nhật phiếu DRAFT transCode={}", savedTrans.getTransCode());
        return this.txExecutor.buildResponse(savedTrans, savedDetails, this.indexById(productsByCode));
    }

    @Transactional(readOnly = true)
    public StockTransResponse getByCode(String transCode) {
        String normalized = StockTransConfirmTxExecutor.normalizeCode(transCode);
        StockTrans trans = this.stockTransRepository.findByTransCode(normalized)
                .orElseThrow(() -> new BusinessException("STOCK_TRANS_NOT_FOUND",
                        "Không tìm thấy phiếu " + normalized, HttpStatus.NOT_FOUND));
        List<StockTransDetail> details = this.stockTransDetailRepository.findByTransIdOrderByDetailIdAsc(trans.getTransId());
        return this.txExecutor.buildResponse(trans, details, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<StockTransSummaryResponse> search(StockTransSearchRequest request) {
        LocalDate today = LocalDate.now();
        if (request.getFromDate().isAfter(request.getToDate())) {
            throw new BusinessException("VALIDATION_ERROR",
                    "fromDate không được lớn hơn toDate", HttpStatus.BAD_REQUEST);
        }
        if (request.getToDate().isAfter(today)) {
            throw new BusinessException("VALIDATION_ERROR",
                    "toDate không được vượt quá ngày hôm nay", HttpStatus.BAD_REQUEST);
        }
        if (ChronoUnit.DAYS.between(request.getFromDate(), request.getToDate()) > 31) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Khoảng ngày tra cứu danh sách phiếu tối đa 31 ngày", HttpStatus.BAD_REQUEST);
        }
        if (StringUtils.isNotBlank(request.getTransType())
                && !StockTransType.isValid(request.getTransType().trim().toUpperCase())) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Loại phiếu chỉ nhận IMPORT, EXPORT hoặc TRANSFER", HttpStatus.BAD_REQUEST);
        }
        if (StringUtils.isNotBlank(request.getStatus())
                && !StockTransStatus.isValid(request.getStatus().trim().toUpperCase())) {
            throw new BusinessException("VALIDATION_ERROR",
                    "Trạng thái phiếu chỉ nhận DRAFT, CONFIRMED hoặc CANCELLED", HttpStatus.BAD_REQUEST);
        }
        return this.stockTransRepository.search(request);
    }

    @Transactional
    public StockTransResponse cancel(String transCode) {
        String normalized = StockTransConfirmTxExecutor.normalizeCode(transCode);
        StockTrans trans = this.stockTransRepository.findByTransCodeForUpdate(normalized)
                .orElseThrow(() -> new BusinessException("STOCK_TRANS_NOT_FOUND",
                        "Không tìm thấy phiếu " + normalized, HttpStatus.NOT_FOUND));

        if (StockTransStatus.CANCELLED.equals(trans.getStatus())) {
            throw new BusinessException("INVALID_STOCK_TRANS_STATUS",
                    "Phiếu " + normalized + " đã bị hủy trước đó",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }

        List<StockTransDetail> details = this.stockTransDetailRepository.findByTransIdOrderByDetailIdAsc(trans.getTransId());
        Map<Long, Product> productMap = this.txExecutor.loadProducts(details);

        if (StockTransStatus.CONFIRMED.equals(trans.getStatus())) {
            TreeSet<StockTransConfirmTxExecutor.StockKey> sortedKeys = this.txExecutor.collectSortedKeys(trans, details);
            Map<StockTransConfirmTxExecutor.StockKey, Stock> stockMap = new LinkedHashMap<>();
            for (StockTransConfirmTxExecutor.StockKey key : sortedKeys) {
                this.stockRepository.findByWarehouseIdAndProductIdForUpdate(key.warehouseId(), key.productId())
                        .ifPresent(s -> stockMap.put(key, s));
            }

            // Hủy IMPORT (trừ lại kho nguồn) hoặc TRANSFER (trừ lại kho đích) phải kiểm tra không làm tồn âm
            if (StockTransType.IMPORT.equals(trans.getTransType()) || StockTransType.TRANSFER.equals(trans.getTransType())) {
                Long whToDeduct = StockTransType.IMPORT.equals(trans.getTransType())
                        ? trans.getWarehouseId()
                        : trans.getToWarehouseId();
                List<InsufficientStockDTO> insufficient = new ArrayList<>();
                for (StockTransDetail detail : details) {
                    StockTransConfirmTxExecutor.StockKey key =
                            new StockTransConfirmTxExecutor.StockKey(whToDeduct, detail.getProductId());
                    Stock stock = stockMap.get(key);
                    long available = stock != null ? stock.getQuantity() : 0L;
                    if (available < detail.getQuantity()) {
                        Product p = productMap.get(detail.getProductId());
                        insufficient.add(new InsufficientStockDTO(
                                p != null ? p.getProductCode() : String.valueOf(detail.getProductId()),
                                detail.getQuantity(),
                                available));
                    }
                }
                if (!insufficient.isEmpty()) {
                    throw new BusinessException("CANNOT_CANCEL_INSUFFICIENT_STOCK",
                            "Không thể hủy phiếu " + normalized + " vì hàng đã được xuất đi",
                            insufficient,
                            HttpStatus.UNPROCESSABLE_CONTENT);
                }
            }

            LocalDateTime now = LocalDateTime.now();
            List<StockTransDetail> orderedDetails = details.stream()
                    .sorted(Comparator.comparing(StockTransDetail::getProductId))
                    .toList();

            for (StockTransDetail detail : orderedDetails) {
                if (StockTransType.IMPORT.equals(trans.getTransType())) {
                    this.txExecutor.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(),
                            -detail.getQuantity(), now);
                } else if (StockTransType.EXPORT.equals(trans.getTransType())) {
                    this.txExecutor.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(),
                            detail.getQuantity(), now);
                } else if (StockTransType.TRANSFER.equals(trans.getTransType())) {
                    if (trans.getWarehouseId() < trans.getToWarehouseId()) {
                        this.txExecutor.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(),
                                detail.getQuantity(), now);
                        this.txExecutor.adjustStock(stockMap, trans.getToWarehouseId(), detail.getProductId(),
                                -detail.getQuantity(), now);
                    } else {
                        this.txExecutor.adjustStock(stockMap, trans.getToWarehouseId(), detail.getProductId(),
                                -detail.getQuantity(), now);
                        this.txExecutor.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(),
                                detail.getQuantity(), now);
                    }
                }
            }
        }

        trans.setStatus(StockTransStatus.CANCELLED);
        StockTrans savedTrans = this.stockTransRepository.saveAndFlush(trans);
        log.info("Hủy phiếu transCode={}", savedTrans.getTransCode());
        return this.txExecutor.buildResponse(savedTrans, details, productMap);
    }

    private String validateAndNormalizeType(String rawType) {
        String transType = rawType == null ? "" : rawType.trim().toUpperCase();
        if (!StockTransType.isValid(transType)) {
            throw new BusinessException("INVALID_TRANS_TYPE",
                    "Loại phiếu chỉ nhận IMPORT, EXPORT hoặc TRANSFER", HttpStatus.BAD_REQUEST);
        }
        return transType;
    }

    private Warehouse requireActiveWarehouse(String rawCode, String label) {
        String code = StockTransConfirmTxExecutor.normalizeCode(rawCode);
        Warehouse wh = this.warehouseRepository.findByWarehouseCode(code)
                .orElseThrow(() -> new BusinessException("WAREHOUSE_NOT_FOUND",
                        "Không tìm thấy " + label + " có mã " + code, HttpStatus.NOT_FOUND));
        if (!MasterStatus.ACTIVE.equals(wh.getStatus())) {
            throw new BusinessException("WAREHOUSE_INACTIVE",
                    "Kho " + code + " đang ở trạng thái INACTIVE, không được dùng trong phiếu mới",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }
        return wh;
    }

    private Warehouse resolveDestWarehouse(String transType, Warehouse sourceWh, String rawDestCode) {
        if (!StockTransType.TRANSFER.equals(transType)) {
            return null;
        }
        if (StringUtils.isBlank(rawDestCode)) {
            throw new BusinessException("MISSING_TO_WAREHOUSE",
                    "Phiếu chuyển kho (TRANSFER) bắt buộc phải có kho đích (toWarehouseCode)",
                    HttpStatus.BAD_REQUEST);
        }
        Warehouse destWh = this.requireActiveWarehouse(rawDestCode, "kho đích");
        if (Objects.equals(sourceWh.getWarehouseId(), destWh.getWarehouseId())) {
            throw new BusinessException("SAME_WAREHOUSE_TRANSFER",
                    "Kho nguồn và kho đích không được trùng nhau", HttpStatus.UNPROCESSABLE_CONTENT);
        }
        return destWh;
    }

    private Map<String, Product> validateAndResolveLines(List<StockTransLineRequest> lines) {
        if (lines == null || lines.isEmpty() || lines.size() > 100) {
            throw new BusinessException("INVALID_LINES_SIZE",
                    "Phiếu phải có từ 1 đến 100 dòng sản phẩm", HttpStatus.BAD_REQUEST);
        }

        Set<String> uniqueCodes = new HashSet<>();
        for (StockTransLineRequest line : lines) {
            String code = StockTransConfirmTxExecutor.normalizeCode(line.getProductCode());
            if (code.isEmpty()) {
                throw new BusinessException("VALIDATION_ERROR", "Thiếu mã sản phẩm trong dòng phiếu", HttpStatus.BAD_REQUEST);
            }
            if (line.getQuantity() == null || line.getQuantity() <= 0) {
                throw new BusinessException("VALIDATION_ERROR",
                        "Số lượng sản phẩm " + code + " phải là số nguyên > 0", HttpStatus.BAD_REQUEST);
            }
            if (!uniqueCodes.add(code)) {
                throw new BusinessException("DUPLICATE_PRODUCT_IN_TRANS",
                        "Sản phẩm " + code + " bị trùng lặp trong cùng một phiếu", HttpStatus.BAD_REQUEST);
            }
        }

        List<Product> products = this.productRepository.findByProductCodeIn(uniqueCodes);
        Map<String, Product> productsByCode = new HashMap<>();
        for (Product product : products) {
            productsByCode.put(product.getProductCode(), product);
        }

        for (String code : uniqueCodes) {
            Product product = productsByCode.get(code);
            if (product == null) {
                throw new BusinessException("PRODUCT_NOT_FOUND",
                        "Không tìm thấy sản phẩm có mã " + code, HttpStatus.NOT_FOUND);
            }
            if (!MasterStatus.ACTIVE.equals(product.getStatus())) {
                throw new BusinessException("PRODUCT_INACTIVE",
                        "Sản phẩm " + code + " đang ở trạng thái INACTIVE, không được dùng trong phiếu mới",
                        HttpStatus.UNPROCESSABLE_CONTENT);
            }
        }
        return productsByCode;
    }

    private List<StockTransDetail> saveDetails(Long transId,
                                               List<StockTransLineRequest> lines,
                                               Map<String, Product> productsByCode) {
        List<StockTransDetail> entities = new ArrayList<>(lines.size());
        for (StockTransLineRequest line : lines) {
            String code = StockTransConfirmTxExecutor.normalizeCode(line.getProductCode());
            Product product = productsByCode.get(code);
            StockTransDetail detail = new StockTransDetail();
            detail.setTransId(transId);
            detail.setProductId(product.getProductId());
            detail.setQuantity(line.getQuantity());
            entities.add(detail);
        }
        return this.stockTransDetailRepository.saveAllAndFlush(entities);
    }

    private Map<Long, Product> indexById(Map<String, Product> productsByCode) {
        Map<Long, Product> map = new HashMap<>();
        for (Product product : productsByCode.values()) {
            map.put(product.getProductId(), product);
        }
        return map;
    }

    private String generateTransCode(String transType) {
        String prefix = switch (transType) {
            case StockTransType.IMPORT -> "PN";
            case StockTransType.EXPORT -> "PX";
            default -> "PC";
        };
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return prefix + "-" + LocalDateTime.now().format(CODE_TIME_FORMAT) + "-" + suffix;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
