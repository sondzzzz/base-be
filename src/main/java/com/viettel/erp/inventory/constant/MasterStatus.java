package com.viettel.erp.inventory.constant;

/**
 * Trạng thái danh mục kho / sản phẩm.
 */
public final class MasterStatus {

    public static final String ACTIVE = "ACTIVE";
    public static final String INACTIVE = "INACTIVE";

    private MasterStatus() {
    }

    public static boolean isValid(String status) {
        return ACTIVE.equals(status) || INACTIVE.equals(status);
    }
}
