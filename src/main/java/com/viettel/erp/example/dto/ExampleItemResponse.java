package com.viettel.erp.example.dto;

import com.viettel.erp.example.entity.ExampleItem;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dữ liệu mặt hàng trả về client. Controller không trả entity trực tiếp.
 */
@Getter
@Builder
public class ExampleItemResponse {

    private final Long itemId;
    private final String itemCode;
    private final String itemName;
    private final BigDecimal price;
    private final Integer status;
    private final String createdUser;
    private final LocalDateTime createdDate;
    private final String updatedUser;
    private final LocalDateTime updatedDate;

    public static ExampleItemResponse from(ExampleItem item) {
        return ExampleItemResponse.builder()
                .itemId(item.getItemId())
                .itemCode(item.getItemCode())
                .itemName(item.getItemName())
                .price(item.getPrice())
                .status(item.getStatus())
                .createdUser(item.getCreatedUser())
                .createdDate(item.getCreatedDate())
                .updatedUser(item.getUpdatedUser())
                .updatedDate(item.getUpdatedDate())
                .build();
    }
}
