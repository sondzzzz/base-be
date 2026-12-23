package com.viettel.erp.inventory.constant;

/**
 * Loại phiếu kho: nhập (IMPORT), xuất (EXPORT), chuyển kho (TRANSFER).
 */
public final class StockTransType {

    public static final String IMPORT = "IMPORT";
    public static final String EXPORT = "EXPORT";
    public static final String TRANSFER = "TRANSFER";

    private StockTransType() {
    }

    public static boolean isValid(String type) {
        return IMPORT.equals(type) || EXPORT.equals(type) || TRANSFER.equals(type);
    }
}
