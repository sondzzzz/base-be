package com.viettel.erp.common.web.response;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Dựng {@code ResponseEntity<ResponseData<T>>}. Controller chỉ dùng {@link #success(Object)};
 * các hàm {@code error} dành cho {@code GlobalExceptionHandler}.
 */
public final class ResponseDataConfiguration {

    private ResponseDataConfiguration() {
    }

    public static <T> ResponseEntity<ResponseData<T>> success(T body) {
        return ResponseEntity.ok(ResponseData.success(body));
    }

    public static <T> ResponseEntity<ResponseData<T>> error(HttpStatus status, String errorCode, String message) {
        return error(status, errorCode, message, null);
    }

    public static <T> ResponseEntity<ResponseData<T>> error(HttpStatus status, String errorCode, String message, T content) {
        return new ResponseEntity<>(ResponseData.error(errorCode, message, content), status);
    }
}
