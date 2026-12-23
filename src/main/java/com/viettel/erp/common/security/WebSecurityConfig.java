package com.viettel.erp.common.security;

import com.viettel.erp.common.web.response.ResponseData;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Resource server: mọi request mang access token (JWT) của Keycloak ở header {@code Authorization: Bearer ...}.
 * Quyền theo URL đọc từ {@link SecurityRulesProperties}; quyền theo method dùng {@code @PreAuthorize}.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true, jsr250Enabled = true)
@RequiredArgsConstructor
public class WebSecurityConfig {

    private final SecurityRulesProperties securityRules;
    private final JsonMapper jsonMapper;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           Converter<Jwt, ? extends AbstractAuthenticationToken> jwtAuthenticationConverter,
                                           @Value("${keycloak.auth-server-url:}") String issuerUri) {
        // Thiếu token / token sai → 401, không đủ quyền theo URL → 403; body cùng dạng ResponseData như mọi API
        AuthenticationEntryPoint unauthorized = (request, response, authException) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"%s\"".formatted(issuerUri));
            this.writeError(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED",
                    "Yêu cầu chưa đăng nhập hoặc token không hợp lệ");
        };
        AccessDeniedHandler forbidden = (request, response, accessDeniedException) ->
                this.writeError(response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn không có quyền thực hiện chức năng này");

        http.oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                .authenticationEntryPoint(unauthorized)
                .accessDeniedHandler(forbidden));
        http.exceptionHandling(eh -> eh
                .authenticationEntryPoint(unauthorized)
                .accessDeniedHandler(forbidden));
        http.cors(cors -> cors.configurationSource(this.corsConfigurationSource()));
        // Không dùng session: trạng thái đăng nhập nằm trong access token
        http.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        // Không có session / cookie nên không cần CSRF
        http.csrf(AbstractHttpConfigurer::disable);

        http.authorizeHttpRequests(request -> {
            for (SecurityRulesProperties.Rule rule : this.securityRules.getRules()) {
                String[] patterns = rule.getPatterns().toArray(new String[0]);
                switch (rule.getAccess()) {
                    case SecurityRulesProperties.PERMIT_ALL -> request.requestMatchers(patterns).permitAll();
                    case SecurityRulesProperties.AUTHENTICATED -> request.requestMatchers(patterns).authenticated();
                    case SecurityRulesProperties.HAS_ROLE ->
                            request.requestMatchers(patterns).hasAnyRole(rule.getRoles().toArray(new String[0]));
                    default -> throw new IllegalStateException("Giá trị access không hợp lệ: " + rule.getAccess());
                }
            }

            switch (this.securityRules.getDefaultAccess()) {
                case SecurityRulesProperties.PERMIT_ALL -> request.anyRequest().permitAll();
                case SecurityRulesProperties.AUTHENTICATED -> request.anyRequest().authenticated();
                case SecurityRulesProperties.HAS_ROLE ->
                        request.anyRequest().hasAnyRole(this.securityRules.getDefaultRoles().toArray(new String[0]));
                default -> throw new IllegalStateException(
                        "Giá trị default-access không hợp lệ: " + this.securityRules.getDefaultAccess());
            }
        });
        return http.build();
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String errorCode, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        this.jsonMapper.writeValue(response.getOutputStream(), ResponseData.error(errorCode, message, null));
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
