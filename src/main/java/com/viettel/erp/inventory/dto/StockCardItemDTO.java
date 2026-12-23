package com.viettel.erp.inventory.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Một dòng biến động trong thẻ kho; {@code balanceAfter} được tính bằng SQL window function.
 */
@Getter
@Builder
public class StockCardItemDTO {

    private final LocalDateTime confirmedDate;
    private final String transCode;
    private final String transType;
    private final Long importQuantity;
    private final Long exportQuantity;
    private final Long balanceAfter;
}
