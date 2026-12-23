package com.viettel.erp.common.web.response;

import lombok.Getter;

import java.util.List;
import java.util.function.Function;

/**
 * Kết quả phân trang trả về client. {@code page} bắt đầu từ 0.
 */
@Getter
public class PageResponse<T> {

    private final List<T> items;
    private final int page;
    private final int size;
    private final long totalElements;
    private final int totalPages;

    public PageResponse(List<T> items, int page, int size, long totalElements) {
        this.items = items;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = size <= 0 ? 0 : (int) Math.ceil((double) totalElements / size);
    }

    /**
     * Đổi kiểu phần tử (vd. entity → DTO), giữ nguyên thông tin phân trang.
     */
    public <R> PageResponse<R> map(Function<? super T, ? extends R> mapper) {
        List<R> mapped = this.items.stream().<R>map(mapper).toList();
        return new PageResponse<>(mapped, this.page, this.size, this.totalElements);
    }
}
