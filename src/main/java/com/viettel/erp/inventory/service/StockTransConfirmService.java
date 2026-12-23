package com.viettel.erp.inventory.service;

import com.viettel.erp.inventory.dto.StockTransResponse;

/**
 * Giao diện xác nhận phiếu kho hỗ trợ nhiều chiến lược xử lý đồng thời (Optimistic / Pessimistic).
 */
public interface StockTransConfirmService {

    StockTransResponse confirm(String transCode);
}
