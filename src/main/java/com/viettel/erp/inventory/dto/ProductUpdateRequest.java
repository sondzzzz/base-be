package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body cập nhật sản phẩm. Bắt buộc gửi kèm {@code version} để kiểm tra optimistic locking.
 */
@Getter
@Setter
public class ProductUpdateRequest {

    @NotBlank(message = "Thiếu tên sản phẩm")
    @Size(max = 200, message = "Tên sản phẩm tối đa 200 ký tự")
    private String name;

    @NotBlank(message = "Thiếu đơn vị tính")
    @Size(max = 50, message = "Đơn vị tính tối đa 50 ký tự")
    private String unit;

    /** Để trống thì giữ nguyên trạng thái hiện tại. */
    private String status;

    @NotNull(message = "Thiếu version của sản phẩm")
    private Long version;
}
