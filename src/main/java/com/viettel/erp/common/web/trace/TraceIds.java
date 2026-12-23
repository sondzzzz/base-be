package com.viettel.erp.common.web.trace;

import org.slf4j.MDC;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.UUID;

/**
 * Trace id của request hiện tại, giữ trong MDC dưới khoá {@value #MDC_KEY}: mọi dòng log của request,
 * header và body trả client mang cùng một giá trị. {@link TraceIdFilter} là nơi duy nhất ghi; chỗ khác chỉ đọc.
 */
public final class TraceIds {

    public static final String MDC_KEY = "trace.id";
    /** Header trả client; client / service khác gửi header này vào thì request dùng lại giá trị đó. */
    public static final String HEADER = "trace-id";
    public static final String REQUEST_ATTRIBUTE = TraceIds.class.getName();

    private TraceIds() {
    }

    /**
     * Trace id của request hiện tại; ngoài request (job, startup) sinh một giá trị mới mỗi lần gọi.
     */
    public static String current() {
        String traceId = MDC.get(MDC_KEY);
        if (traceId != null) {
            return traceId;
        }
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        Object fromRequest = attributes == null
                ? null
                : attributes.getAttribute(REQUEST_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        return fromRequest != null ? fromRequest.toString() : newTraceId();
    }

    /**
     * 32 ký tự hex, không gạch.
     */
    public static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
