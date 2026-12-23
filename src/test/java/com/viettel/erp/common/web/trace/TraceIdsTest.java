package com.viettel.erp.common.web.trace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class TraceIdsTest {

    @AfterEach
    void tearDown() {
        MDC.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void mdcBiXoa_vanLayTraceIdCuaRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(TraceIds.REQUEST_ATTRIBUTE, "abc123");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(TraceIds.current()).isEqualTo("abc123");
    }

    @Test
    void uuTienMdc() {
        MDC.put(TraceIds.MDC_KEY, "fromMdc");
        assertThat(TraceIds.current()).isEqualTo("fromMdc");
    }
}
