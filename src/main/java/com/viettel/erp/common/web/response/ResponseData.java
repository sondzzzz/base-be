package com.viettel.erp.common.web.response;

import com.viettel.erp.common.web.trace.TraceIds;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Body chung của mọi API.
 * <pre>
 *   thành công: { "success": true,  "content": {...}, "traceId": "..." }
 *   lỗi:        { "success": false, "errorCode": "EXAMPLE_ITEM_NOT_FOUND", "errorMessage": "...", "traceId": "..." }
 * </pre>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResponseData<T> {

    private boolean success;
    private String errorCode;
    private String errorMessage;
    private T content;
    /** Trace id của request, dùng để tra log; để trống thì lấy của request hiện tại (xem {@link TraceIds}). */
    private String traceId;

    public String getTraceId() {
        return this.traceId != null ? this.traceId : TraceIds.current();
    }

    public static <T> ResponseData<T> success(T content) {
        return ResponseData.<T>builder()
                .success(true)
                .content(content)
                .build();
    }

    public static <T> ResponseData<T> error(String errorCode, String errorMessage, T content) {
        return ResponseData.<T>builder()
                .success(false)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .content(content)
                .build();
    }
}
