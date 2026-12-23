package com.viettel.erp.example.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

/**
 * Tham số tìm kiếm (query string). Trường để trống thì không lọc theo trường đó.
 */
@Getter
@Setter
public class ExampleItemSearchRequest {

    /** Tìm gần đúng theo mã hoặc tên, không phân biệt hoa thường. */
    private String keyword;

    private Integer status;

    @Min(value = 0, message = "Tham số page không được âm")
    private int page = 0;

    @Min(value = 1, message = "Tham số size tối thiểu là 1")
    @Max(value = 200, message = "Tham số size tối đa là 200")
    private int size = 20;
}
