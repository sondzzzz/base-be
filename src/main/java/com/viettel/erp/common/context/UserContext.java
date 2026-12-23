package com.viettel.erp.common.context;

import com.viettel.erp.common.exception.BusinessException;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import java.util.Set;

/**
 * Thông tin user của request hiện tại, đọc từ JWT (bean request-scope: mỗi request một đối tượng,
 * tạo khi được dùng lần đầu sau security filter).
 * <p>
 * Business code cần username / role thì inject lớp này, không đọc {@code SecurityContextHolder} trực tiếp.
 * API public (không token) vẫn inject được: {@link #isAuthenticated()} = false.
 * Gọi ngoài request (job, {@code @PostConstruct}) ném {@code ScopeNotActiveException}.
 */
@Getter
@Component
@RequestScope
public class UserContext {

    public static final String CLAIM_PREFERRED_USERNAME = "preferred_username";
    public static final String CLAIM_NAME = "name";
    public static final String CLAIM_EMAIL = "email";

    private static final String ROLE_PREFIX = "ROLE_";

    private boolean authenticated;
    private Jwt jwt;
    /** Claim {@code sub}: id của user trên Keycloak. */
    private String subject;
    /** Claim {@code preferred_username}: tên đăng nhập, dùng cho các cột audit (CREATED_USER...). */
    private String preferredUsername;
    private String fullName;
    private String email;
    /** Authority lấy từ JWT ({@code ROLE_xxx}, {@code SCOPE_xxx}), xem {@code JwtAuthConverter}. */
    private Set<String> authorities = Set.of();

    @PostConstruct
    void init() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Jwt token)) {
            return;
        }
        this.authenticated = true;
        this.jwt = token;
        this.subject = token.getSubject();
        this.preferredUsername = token.getClaimAsString(CLAIM_PREFERRED_USERNAME);
        this.fullName = token.getClaimAsString(CLAIM_NAME);
        this.email = token.getClaimAsString(CLAIM_EMAIL);
        this.authorities = Set.copyOf(AuthorityUtils.authorityListToSet(authentication.getAuthorities()));
    }

    /**
     * Username của user đang đăng nhập; ném lỗi 401 nếu request không có token hợp lệ.
     */
    public String requireUsername() {
        if (!this.authenticated || StringUtils.isBlank(this.preferredUsername)) {
            throw new BusinessException("UNAUTHENTICATED", "Yêu cầu chưa đăng nhập", null, HttpStatus.UNAUTHORIZED);
        }
        return this.preferredUsername;
    }

    /**
     * Chấp nhận cả {@code xxx} và {@code ROLE_xxx}.
     */
    public boolean hasRole(String role) {
        return this.authorities.contains(role) || this.authorities.contains(ROLE_PREFIX + role);
    }

    public String getClaim(String claim) {
        return this.jwt == null ? null : this.jwt.getClaimAsString(claim);
    }

    /**
     * Access token gốc, dùng khi cần gọi tiếp sang service khác thay mặt user.
     */
    public String getTokenValue() {
        return this.jwt == null ? null : this.jwt.getTokenValue();
    }
}
