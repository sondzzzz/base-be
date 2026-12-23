package com.viettel.erp.common.exception;

import com.viettel.erp.common.web.response.ResponseData;
import com.viettel.erp.common.web.response.ResponseDataConfiguration;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;

import java.util.List;

/**
 * Đổi mọi exception thành {@link ResponseData} để client luôn nhận cùng một dạng body.
 * Controller / service không tự try-catch để dựng response lỗi: ném {@link BusinessException} là đủ.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String VALIDATION_ERROR = "VALIDATION_ERROR";

    // ===== Lỗi nghiệp vụ =====
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ResponseData<Object>> handleBusiness(BusinessException ex) {
        if (ex.getHttpStatus().is5xxServerError()) {
            log.error("BusinessException: code={} message={}", ex.getErrorCode(), ex.getMessage(), ex);
        } else {
            log.warn("BusinessException: code={} message={}", ex.getErrorCode(), ex.getMessage());
        }
        return ResponseDataConfiguration.error(ex.getHttpStatus(), ex.getErrorCode(), ex.getMessage(), ex.getContent());
    }

    // ===== 400: validate body / tham số, trả message của lỗi đầu tiên (message khai báo trên DTO) =====
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<ResponseData<Object>> handleValidation(BindException ex) {
        log.warn("Validation error: {}", ex.getMessage());
        return badRequest(firstMessage(ex.getBindingResult().getAllErrors()));
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ResponseData<Object>> handleMethodValidation(HandlerMethodValidationException ex) {
        log.warn("Method validation error: {}", ex.getMessage());
        return badRequest(firstMessage(ex.getAllErrors()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ResponseData<Object>> handleConstraint(ConstraintViolationException ex) {
        log.warn("Constraint violation: {}", ex.getMessage());
        String message = ex.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .filter(StringUtils::isNotBlank)
                .findFirst().orElse("Dữ liệu gửi lên không hợp lệ");
        return badRequest(message);
    }

    // ===== 400: body không đọc được (JSON hỏng / sai kiểu / thiếu body) =====
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ResponseData<Object>> handleNotReadable(HttpMessageNotReadableException ex) {
        log.warn("Message not readable: {}", ex.getMessage());
        String field = jsonPath(ex);
        return badRequest(field.isEmpty()
                ? "Dữ liệu gửi lên không đúng định dạng"
                : "Trường " + field + " sai kiểu dữ liệu");
    }

    // ===== 400: thiếu / sai kiểu @RequestParam, @PathVariable =====
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ResponseData<Object>> handleMissingParameter(MissingServletRequestParameterException ex) {
        log.warn("Missing parameter: {}", ex.getMessage());
        return badRequest("Thiếu tham số " + ex.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ResponseData<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.warn("Parameter type mismatch: {}", ex.getMessage());
        return badRequest("Tham số " + ex.getName() + " sai kiểu dữ liệu");
    }

    // ===== 403: không đủ quyền (@PreAuthorize) =====
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ResponseData<Object>> handleAccessDenied(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        return ResponseDataConfiguration.error(HttpStatus.FORBIDDEN, "FORBIDDEN",
                "Bạn không có quyền thực hiện chức năng này");
    }

    // ===== 404 / 405: sai đường dẫn hoặc sai HTTP method =====
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ResponseData<Object>> handleNotFound(Exception ex) {
        log.warn("Not found: {}", ex.getMessage());
        return ResponseDataConfiguration.error(HttpStatus.NOT_FOUND, "NOT_FOUND", "Không tìm thấy đường dẫn");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ResponseData<Object>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        log.warn("Method not supported: {}", ex.getMessage());
        return ResponseDataConfiguration.error(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "Đường dẫn không hỗ trợ phương thức " + ex.getMethod());
    }

    // ===== 500: lỗi chưa lường trước. Chi tiết chỉ ghi log, không trả ra client =====
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseData<Object>> handleAll(Exception ex) {
        log.error("Unhandled exception: {}", ex.getMessage(), ex);
        return ResponseDataConfiguration.error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Hệ thống gặp lỗi, vui lòng thử lại sau");
    }

    private static ResponseEntity<ResponseData<Object>> badRequest(String message) {
        return ResponseDataConfiguration.error(HttpStatus.BAD_REQUEST, VALIDATION_ERROR, message);
    }

    private static String firstMessage(List<? extends MessageSourceResolvable> errors) {
        for (MessageSourceResolvable error : errors) {
            if (error instanceof FieldError fieldError && fieldError.isBindingFailure()) {
                return "Trường " + fieldError.getField() + " sai kiểu dữ liệu";
            }
            if (StringUtils.isNotBlank(error.getDefaultMessage())) {
                return error.getDefaultMessage();
            }
            if (error instanceof FieldError fieldError) {
                return "Trường " + fieldError.getField() + " không hợp lệ";
            }
        }
        return "Dữ liệu gửi lên không hợp lệ";
    }

    /**
     * Đường dẫn trường lỗi trong JSON (vd. {@code lines[0].quantity}); rỗng nếu JSON hỏng cú pháp / thiếu body.
     */
    private static String jsonPath(Throwable ex) {
        for (Throwable t = ex; t != null && t.getCause() != t; t = t.getCause()) {
            if (t instanceof JacksonException je) {
                StringBuilder path = new StringBuilder();
                for (JacksonException.Reference ref : je.getPath()) {
                    if (ref.getPropertyName() != null) {
                        path.append(path.isEmpty() ? "" : ".").append(ref.getPropertyName());
                    } else if (ref.getIndex() >= 0) {
                        path.append('[').append(ref.getIndex()).append(']');
                    }
                }
                return path.toString();
            }
        }
        return "";
    }
}
