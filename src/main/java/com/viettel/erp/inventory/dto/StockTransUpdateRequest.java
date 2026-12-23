package com.viettel.erp.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Body cập nhật phiếu kho (chỉ áp dụng khi phiếu còn ở trạng thái DRAFT).
 */
@Getter
@Setter
public class StockTransUpdateRequest {

    @NotBlank(message = "Thiếu loại phiếu")
    private String transType;

    @NotBlank(message = "Thiếu mã kho")
    private String warehouseCode;

    /** Bắt buộc khi transType là TRANSFER. */
    private String toWarehouseCode;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
    private String note;

    /** Tuỳ chọn: gửi kèm version để kiểm tra xung đột cập nhật đồng thời. */
    private Long version;

    @NotEmpty(message = "Phiếu phải có ít nhất 1 dòng sản phẩm")
    @Size(min = 1, max = 100, message = "Phiếu chỉ được phép có từ 1 đến 100 dòng sản phẩm")
    @Valid
    private List<StockTransLineRequest> lines;
}
