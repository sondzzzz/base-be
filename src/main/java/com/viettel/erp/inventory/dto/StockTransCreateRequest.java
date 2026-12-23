package com.viettel.erp.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Body tạo mới phiếu kho ở trạng thái DRAFT.
 */
@Getter
@Setter
public class StockTransCreateRequest {

    /** Để trống thì hệ thống tự sinh mã phiếu. */
    @Size(max = 50, message = "Mã phiếu tối đa 50 ký tự")
    private String transCode;

    @NotBlank(message = "Thiếu loại phiếu")
    private String transType;

    @NotBlank(message = "Thiếu mã kho")
    private String warehouseCode;

    /** Bắt buộc khi transType là TRANSFER. */
    private String toWarehouseCode;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
    private String note;

    @NotEmpty(message = "Phiếu phải có ít nhất 1 dòng sản phẩm")
    @Size(min = 1, max = 100, message = "Phiếu chỉ được phép có từ 1 đến 100 dòng sản phẩm")
    @Valid
    private List<StockTransLineRequest> lines;
}
