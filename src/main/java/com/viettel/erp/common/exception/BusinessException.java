package com.viettel.erp.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Lỗi nghiệp vụ trả về client. {@code errorCode} là chuỗi mô tả viết HOA_GẠCH_DƯỚI (vd. {@code EXAMPLE_ITEM_NOT_FOUND}),
 * {@code message} là câu tiếng Việt cho người dùng. HTTP status mặc định 400.
 * {@code GlobalExceptionHandler} đổi exception này thành {@code ResponseData}.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus httpStatus;
    /** Dữ liệu kèm theo lỗi (tuỳ chọn), trả ở trường {@code content} của response. */
    private final transient Object content;

    public BusinessException(String errorCode, String message, Object content, HttpStatus httpStatus) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus != null ? httpStatus : HttpStatus.BAD_REQUEST;
        this.content = content;
    }

    public BusinessException(String errorCode, String message) {
        this(errorCode, message, null, HttpStatus.BAD_REQUEST);
    }

    public BusinessException(String errorCode, String message, HttpStatus httpStatus) {
        this(errorCode, message, null, httpStatus);
    }

    public BusinessException(String errorCode, String message, Object content) {
        this(errorCode, message, content, HttpStatus.BAD_REQUEST);
    }
}
