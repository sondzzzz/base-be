package com.viettel.erp.inventory.constant;

/**
 * Trạng thái phiếu kho: DRAFT -> CONFIRMED -> CANCELLED, hoặc DRAFT -> CANCELLED.
 */
public final class StockTransStatus {

    public static final String DRAFT = "DRAFT";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String CANCELLED = "CANCELLED";

    private StockTransStatus() {
    }

    public static boolean isValid(String status) {
        return DRAFT.equals(status) || CONFIRMED.equals(status) || CANCELLED.equals(status);
    }
}
