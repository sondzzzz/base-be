package com.viettel.erp.inventory.service;

import com.viettel.erp.common.exception.BusinessException;
import com.viettel.erp.inventory.dto.StockTransResponse;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Xác nhận phiếu bằng Optimistic Locking ({@code @Version}).
 * Tự thử lại tối đa {@code maxRetries} lần (mỗi lần trong một transaction mới); hết lượt trả 409 Conflict.
 */
@Slf4j
@Service("optimisticStockTransConfirmService")
@RequiredArgsConstructor
public class OptimisticStockTransConfirmService implements StockTransConfirmService {

    private final StockTransConfirmTxExecutor txExecutor;

    @Value("${inventory.optimistic.max-retries:3}")
    private int maxRetries;

    @Override
    public StockTransResponse confirm(String transCode) {
        int attempt = 0;
        while (true) {
            try {
                return this.txExecutor.confirmOptimisticOnce(transCode);
            } catch (ObjectOptimisticLockingFailureException | OptimisticLockException | DataIntegrityViolationException ex) {
                if (ex instanceof DataIntegrityViolationException dive && isQuantityCheckViolation(dive)) {
                    throw new BusinessException("INSUFFICIENT_STOCK",
                            "Không đủ tồn kho để xác nhận phiếu " + transCode,
                            HttpStatus.UNPROCESSABLE_CONTENT);
                }
                if (attempt >= this.maxRetries) {
                    log.warn("Xác nhận phiếu {} (OPTIMISTIC) xung đột sau {} lần thử lại", transCode, this.maxRetries);
                    throw new BusinessException("OPTIMISTIC_LOCK_CONFLICT",
                            "Xung đột cập nhật tồn kho đồng thời sau " + this.maxRetries + " lần thử lại",
                            HttpStatus.CONFLICT);
                }
                attempt++;
                log.debug("Retry optimistic confirm transCode={} lần {}/{}", transCode, attempt, this.maxRetries);
                this.pauseBriefly(attempt);
            }
        }
    }

    private void pauseBriefly(int attempt) {
        long sleepMs = ThreadLocalRandom.current().nextLong(5L, 15L + attempt * 10L);
        try {
            Thread.sleep(sleepMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean isQuantityCheckViolation(DataIntegrityViolationException ex) {
        String message = ex.getMostSpecificCause() != null ? ex.getMostSpecificCause().getMessage() : ex.getMessage();
        return message != null && (message.contains("STOCK_CK_QUANTITY_NON_NEG") || message.contains("ORA-02290"));
    }
}
