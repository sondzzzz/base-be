package com.viettel.erp.common.web.trace;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.regex.Pattern;

/**
 * Gắn một trace id cho mỗi request, chạy trước security filter: dùng lại header {@code trace-id} nếu client gửi
 * giá trị hợp lệ, không thì sinh mới. Ghi vào MDC cho log và header response {@link TraceIds#HEADER}.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    private static final Pattern HEX_TRACE_ID = Pattern.compile("[0-9a-fA-F]{16,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = resolve(request);
        MDC.put(TraceIds.MDC_KEY, traceId);
        request.setAttribute(TraceIds.REQUEST_ATTRIBUTE, traceId);
        response.setHeader(TraceIds.HEADER, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(TraceIds.MDC_KEY);
        }
    }

    private static String resolve(HttpServletRequest request) {
        String header = StringUtils.trimToNull(request.getHeader(TraceIds.HEADER));
        if (header != null && HEX_TRACE_ID.matcher(header).matches()) {
            return header.toLowerCase();
        }
        return TraceIds.newTraceId();
    }
}
