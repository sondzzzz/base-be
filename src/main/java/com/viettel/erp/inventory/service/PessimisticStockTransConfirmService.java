package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.dto.StockTransResponse;
import com.viettel.erp.inventory.entity.StockTrans;
import com.viettel.erp.inventory.repository.StockTransRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Xác nhận phiếu bằng Pessimistic Locking ({@code SELECT ... FOR UPDATE}).
 * Khóa các dòng {@code STOCK} theo thứ tự cố định {@code (WAREHOUSE_ID, PRODUCT_ID)} để chống deadlock.
 */
@Slf4j
@Primary
@Service("pessimisticStockTransConfirmService")
@RequiredArgsConstructor
public class PessimisticStockTransConfirmService implements StockTransConfirmService {

    private final StockTransRepository stockTransRepository;
    private final StockTransConfirmTxExecutor txExecutor;

    @Override
    @Transactional
    public StockTransResponse confirm(String transCode) {
        String normalized = StockTransConfirmTxExecutor.normalizeCode(transCode);
        StockTrans trans = this.stockTransRepository.findByTransCodeForUpdate(normalized)
                .orElseThrow(() -> new BusinessException("STOCK_TRANS_NOT_FOUND",
                        "Không tìm thấy phiếu " + normalized, HttpStatus.NOT_FOUND));
        StockTransResponse response = this.txExecutor.executeConfirm(trans, true);
        log.info("Xác nhận phiếu (PESSIMISTIC) transCode={}", response.getTransCode());
        return response;
    }
}
