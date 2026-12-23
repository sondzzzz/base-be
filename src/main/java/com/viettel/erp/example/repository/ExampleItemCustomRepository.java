package com.viettel.erp.example.repository;

import com.viettel.erp.common.web.response.PageResponse;
import com.viettel.erp.example.dto.ExampleItemSearchRequest;
import com.viettel.erp.example.dto.ExampleItemStatDTO;
import com.viettel.erp.example.entity.ExampleItem;

import java.util.List;

/**
 * Phần truy vấn tự viết của {@link ExampleItemRepository}. Hiện thực ở
 * {@code impl/ExampleItemCustomRepositoryImpl}: Spring Data tự ghép nhờ tên lớp = tên interface + {@code Impl}.
 */
public interface ExampleItemCustomRepository {

    /**
     * Tìm kiếm có điều kiện tuỳ chọn và phân trang (SQL động qua {@code EntityManager}).
     */
    PageResponse<ExampleItem> search(ExampleItemSearchRequest request);

    /**
     * Thống kê số lượng và tổng giá theo trạng thái (thủ tục {@code EXAMPLE_ITEM_STAT_BY_STATUS} qua JDBC).
     *
     * @param status null = mọi trạng thái
     */
    List<ExampleItemStatDTO> statByStatus(Integer status);
}
