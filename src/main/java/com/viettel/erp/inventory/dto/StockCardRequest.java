package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Tham số tra cứu thẻ kho.
 */
@Getter
@Setter
public class StockCardRequest {

    @NotBlank(message = "Thiếu mã kho (warehouseCode)")
    private String warehouseCode;

    @NotBlank(message = "Thiếu mã sản phẩm (productCode)")
    private String productCode;

    @NotNull(message = "Thiếu ngày bắt đầu (fromDate)")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @NotNull(message = "Thiếu ngày kết thúc (toDate)")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;
}
