package com.viettel.erp.inventory.dto;

import com.viettel.erp.inventory.entity.Product;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Dữ liệu sản phẩm trả về client.
 */
@Getter
@Builder
public class ProductResponse {

    private final Long productId;
    private final String productCode;
    private final String name;
    private final String unit;
    private final String status;
    private final Long version;
    private final LocalDateTime createdDate;
    private final LocalDateTime updatedDate;

    public static ProductResponse from(Product product) {
        return ProductResponse.builder()
                .productId(product.getProductId())
                .productCode(product.getProductCode())
                .name(product.getName())
                .unit(product.getUnit())
                .status(product.getStatus())
                .version(product.getVersion())
                .createdDate(product.getCreatedDate())
                .updatedDate(product.getUpdatedDate())
                .build();
    }
}
