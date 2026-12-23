package com.viettel.erp.inventory.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * Body cập nhật kho. Bắt buộc gửi kèm {@code version} để kiểm tra optimistic locking.
 */
@Getter
@Setter
public class WarehouseUpdateRequest {

    @NotBlank(message = "Thiếu tên kho")
    @Size(max = 200, message = "Tên kho tối đa 200 ký tự")
    private String name;

    @Size(max = 500, message = "Địa chỉ kho tối đa 500 ký tự")
    private String address;

    /** Để trống thì giữ nguyên trạng thái hiện tại. */
    private String status;

    @NotNull(message = "Thiếu version của kho")
    private Long version;
}
