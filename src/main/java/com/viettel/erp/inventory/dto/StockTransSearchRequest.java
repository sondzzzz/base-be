package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * Tham số tra cứu danh sách phiếu kho.
 */
@Getter
@Setter
public class StockTransSearchRequest {

    @NotNull(message = "Thiếu ngày bắt đầu (fromDate)")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @NotNull(message = "Thiếu ngày kết thúc (toDate)")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    private String transType;

    private String status;

    private String warehouseCode;

    private String productCode;

    @Min(value = 0, message = "Tham số page không được âm")
    private int page = 0;

    @Min(value = 1, message = "Tham số size tối thiểu là 1")
    @Max(value = 100, message = "Tham số size tối đa là 100")
    private int size = 20;
}
