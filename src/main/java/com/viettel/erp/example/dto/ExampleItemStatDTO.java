package com.viettel.erp.example.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Một dòng kết quả của thủ tục {@code EXAMPLE_ITEM_STAT_BY_STATUS}.
 * Tên field khớp tên cột của cursor (bỏ gạch dưới): {@code STATUS}, {@code TOTAL_ITEM}, {@code TOTAL_PRICE}.
 */
@Getter
@Setter
@NoArgsConstructor
public class ExampleItemStatDTO {

    private Integer status;
    private Long totalItem;
    private BigDecimal totalPrice;
}
