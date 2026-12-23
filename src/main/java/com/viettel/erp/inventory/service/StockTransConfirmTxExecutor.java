package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.constant.StockTransStatus;
import com.viettel.erp.inventory.constant.StockTransType;
import com.viettel.erp.inventory.dto.InsufficientStockDTO;
import com.viettel.erp.inventory.dto.StockTransLineResponse;
import com.viettel.erp.inventory.dto.StockTransResponse;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Hỗ trợ chung cho luồng xác nhận phiếu và dựng response.
 * Tách thành bean riêng để {@code OptimisticStockTransConfirmService} retry ngoài phạm vi {@code @Transactional}.
 */
@Component
@RequiredArgsConstructor
public class StockTransConfirmTxExecutor {

    private static final Comparator<StockKey> STOCK_KEY_ORDER =
            Comparator.comparing(StockKey::warehouseId).thenComparing(StockKey::productId);

    private final StockTransRepository stockTransRepository;
    private final StockTransDetailRepository stockTransDetailRepository;
    private final StockRepository stockRepository;
    private final WarehouseRepository warehouseRepository;
    private final ProductRepository productRepository;

    @Transactional
    public StockTransResponse confirmOptimisticOnce(String transCode) {
        String normalized = normalizeCode(transCode);
        StockTrans trans = this.stockTransRepository.findByTransCode(normalized)
                .orElseThrow(() -> new BusinessException("STOCK_TRANS_NOT_FOUND",
                        "Không tìm thấy phiếu " + normalized, HttpStatus.NOT_FOUND));
        return this.executeConfirm(trans, false);
    }

    public StockTransResponse executeConfirm(StockTrans trans, boolean pessimisticLock) {
        if (!StockTransStatus.DRAFT.equals(trans.getStatus())) {
            throw new BusinessException("INVALID_STOCK_TRANS_STATUS",
                    "Chỉ có thể xác nhận phiếu ở trạng thái DRAFT (trạng thái hiện tại: " + trans.getStatus() + ")",
                    HttpStatus.UNPROCESSABLE_CONTENT);
        }

        List<StockTransDetail> details = this.stockTransDetailRepository.findByTransIdOrderByDetailIdAsc(trans.getTransId());
        if (details.isEmpty()) {
            throw new BusinessException("STOCK_TRANS_EMPTY_LINES",
                    "Phiếu không có dòng sản phẩm nào", HttpStatus.UNPROCESSABLE_CONTENT);
        }

        Map<Long, Product> productMap = this.loadProducts(details);
        TreeSet<StockKey> sortedKeys = this.collectSortedKeys(trans, details);

        Map<StockKey, Stock> stockMap = new LinkedHashMap<>();
        for (StockKey key : sortedKeys) {
            Stock stock = pessimisticLock
                    ? this.stockRepository.findByWarehouseIdAndProductIdForUpdate(key.warehouseId(), key.productId()).orElse(null)
                    : this.stockRepository.findByWarehouseIdAndProductId(key.warehouseId(), key.productId()).orElse(null);
            if (stock != null) {
                stockMap.put(key, stock);
            }
        }

        // Kiểm tra tồn kho trước khi cập nhật bất kỳ dòng nào
        if (StockTransType.EXPORT.equals(trans.getTransType()) || StockTransType.TRANSFER.equals(trans.getTransType())) {
            List<InsufficientStockDTO> insufficient = new ArrayList<>();
            for (StockTransDetail detail : details) {
                StockKey srcKey = new StockKey(trans.getWarehouseId(), detail.getProductId());
                Stock srcStock = stockMap.get(srcKey);
                long available = srcStock != null ? srcStock.getQuantity() : 0L;
                if (available < detail.getQuantity()) {
                    Product product = productMap.get(detail.getProductId());
                    insufficient.add(new InsufficientStockDTO(
                            product != null ? product.getProductCode() : String.valueOf(detail.getProductId()),
                            detail.getQuantity(),
                            available));
                }
            }
            if (!insufficient.isEmpty()) {
                throw new BusinessException("INSUFFICIENT_STOCK",
                        "Không đủ tồn kho để xác nhận phiếu " + trans.getTransCode(),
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
                this.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(), detail.getQuantity(), now);
            } else if (StockTransType.EXPORT.equals(trans.getTransType())) {
                this.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(), -detail.getQuantity(), now);
            } else if (StockTransType.TRANSFER.equals(trans.getTransType())) {
                // Luôn xử lý theo thứ tự warehouseId nhỏ hơn trước để nhất quán
                if (trans.getWarehouseId() < trans.getToWarehouseId()) {
                    this.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(), -detail.getQuantity(), now);
                    this.adjustStock(stockMap, trans.getToWarehouseId(), detail.getProductId(), detail.getQuantity(), now);
                } else {
                    this.adjustStock(stockMap, trans.getToWarehouseId(), detail.getProductId(), detail.getQuantity(), now);
                    this.adjustStock(stockMap, trans.getWarehouseId(), detail.getProductId(), -detail.getQuantity(), now);
                }
            }
        }

        trans.setStatus(StockTransStatus.CONFIRMED);
        trans.setConfirmedDate(now);
        StockTrans savedTrans = this.stockTransRepository.saveAndFlush(trans);
        return this.buildResponse(savedTrans, details, productMap);
    }

    public StockTransResponse buildResponse(StockTrans trans, List<StockTransDetail> details, Map<Long, Product> productMap) {
        Warehouse sourceWh = this.warehouseRepository.findById(trans.getWarehouseId()).orElse(null);
        Warehouse destWh = trans.getToWarehouseId() != null
                ? this.warehouseRepository.findById(trans.getToWarehouseId()).orElse(null)
                : null;

        Map<Long, Product> resolvedProducts = productMap != null ? productMap : this.loadProducts(details);
        List<StockTransLineResponse> lines = details.stream()
                .map(d -> {
                    Product p = resolvedProducts.get(d.getProductId());
                    return StockTransLineResponse.builder()
                            .detailId(d.getDetailId())
                            .productId(d.getProductId())
                            .productCode(p != null ? p.getProductCode() : null)
                            .productName(p != null ? p.getName() : null)
                            .unit(p != null ? p.getUnit() : null)
                            .quantity(d.getQuantity())
                            .build();
                })
                .toList();

        return StockTransResponse.builder()
                .transId(trans.getTransId())
                .transCode(trans.getTransCode())
                .transType(trans.getTransType())
                .warehouseId(trans.getWarehouseId())
                .warehouseCode(sourceWh != null ? sourceWh.getWarehouseCode() : null)
                .warehouseName(sourceWh != null ? sourceWh.getName() : null)
                .toWarehouseId(trans.getToWarehouseId())
                .toWarehouseCode(destWh != null ? destWh.getWarehouseCode() : null)
                .toWarehouseName(destWh != null ? destWh.getName() : null)
                .status(trans.getStatus())
                .note(trans.getNote())
                .createdDate(trans.getCreatedDate())
                .confirmedDate(trans.getConfirmedDate())
                .version(trans.getVersion())
                .lines(lines)
                .build();
    }

    public TreeSet<StockKey> collectSortedKeys(StockTrans trans, List<StockTransDetail> details) {
        TreeSet<StockKey> keys = new TreeSet<>(STOCK_KEY_ORDER);
        for (StockTransDetail detail : details) {
            keys.add(new StockKey(trans.getWarehouseId(), detail.getProductId()));
            if (StockTransType.TRANSFER.equals(trans.getTransType()) && trans.getToWarehouseId() != null) {
                keys.add(new StockKey(trans.getToWarehouseId(), detail.getProductId()));
            }
        }
        return keys;
    }

    public Map<Long, Product> loadProducts(List<StockTransDetail> details) {
        List<Long> productIds = details.stream().map(StockTransDetail::getProductId).distinct().toList();
        if (productIds.isEmpty()) {
            return new HashMap<>();
        }
        return this.productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getProductId, Function.identity()));
    }

    public void adjustStock(Map<StockKey, Stock> stockMap, Long warehouseId, Long productId, long delta, LocalDateTime now) {
        StockKey key = new StockKey(warehouseId, productId);
        Stock stock = stockMap.get(key);
        if (stock == null) {
            if (delta < 0) {
                throw new BusinessException("INSUFFICIENT_STOCK",
                        "Không đủ tồn kho cho sản phẩm id=" + productId + " tại kho id=" + warehouseId,
                        HttpStatus.UNPROCESSABLE_CONTENT);
            }
            stock = new Stock();
            stock.setWarehouseId(warehouseId);
            stock.setProductId(productId);
            stock.setQuantity(delta);
            stock.setUpdatedDate(now);
            Stock saved = this.stockRepository.saveAndFlush(stock);
            stockMap.put(key, saved);
        } else {
            long newQty = stock.getQuantity() + delta;
            if (newQty < 0) {
                throw new BusinessException("INSUFFICIENT_STOCK",
                        "Không đủ tồn kho cho sản phẩm id=" + productId + " tại kho id=" + warehouseId,
                        HttpStatus.UNPROCESSABLE_CONTENT);
            }
            stock.setQuantity(newQty);
            stock.setUpdatedDate(now);
            Stock saved = this.stockRepository.saveAndFlush(stock);
            stockMap.put(key, saved);
        }
    }

    public static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }

    public record StockKey(Long warehouseId, Long productId) {
    }
}
