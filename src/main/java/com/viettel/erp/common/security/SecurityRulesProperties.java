package com.viettel.erp.common.security;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Phân quyền theo URL, khai báo trong {@code config/base-config-security-rules.yml}.
 * Rule được xét theo thứ tự khai báo; URL không khớp rule nào dùng {@code default-access}.
 */
@ConfigurationProperties(prefix = "base-service.security")
@Getter
@Setter
public class SecurityRulesProperties {

    public static final String PERMIT_ALL = "permitAll";
    public static final String AUTHENTICATED = "authenticated";
    public static final String HAS_ROLE = "hasRole";

    private List<Rule> rules = new ArrayList<>();
    private String defaultAccess = AUTHENTICATED;
    private List<String> defaultRoles = new ArrayList<>();

    @Data
    public static class Rule {
        private List<String> patterns = new ArrayList<>();
        /** {@code permitAll} | {@code authenticated} | {@code hasRole} */
        private String access;
        /** Role Keycloak (không có tiền tố {@code ROLE_}), dùng khi {@code access = hasRole}. */
        private List<String> roles = new ArrayList<>();
    }
}
