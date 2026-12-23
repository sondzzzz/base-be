package com.viettel.erp.inventory.repository;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.inventory.dto.ProductSearchRequest;
import com.viettel.erp.inventory.entity.Product;

/**
 * Truy vấn động trên bảng {@code PRODUCT}.
 */
public interface ProductCustomRepository {

    PageResponse<Product> search(ProductSearchRequest request);
}
