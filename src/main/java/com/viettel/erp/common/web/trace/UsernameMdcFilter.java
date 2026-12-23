package com.viettel.erp.common.web.trace;

import com.viettel.erp.common.context.UserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Ghi username (claim {@code preferred_username}) vào MDC khoá {@value #MDC_KEY} cho log / logstash; chạy sau security filter.
 */
@Component
@Order(UsernameMdcFilter.ORDER)
public class UsernameMdcFilter extends OncePerRequestFilter {

    public static final String MDC_KEY = "username";
    /**
     * Ngay sau springSecurityFilterChain (Spring Boot đăng ký ở order -100).
     */
    static final int ORDER = -99;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            String username = jwt.getToken().getClaimAsString(UserContext.CLAIM_PREFERRED_USERNAME);
            if (username != null) {
                MDC.put(MDC_KEY, username);
            }
        }
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }
}
