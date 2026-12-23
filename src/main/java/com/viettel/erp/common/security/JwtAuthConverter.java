package com.viettel.erp.common.security;

import lombok.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Đổi JWT của Keycloak thành {@code Authentication} của Spring Security:
 * <ul>
 *   <li>scope trong token → authority {@code SCOPE_xxx};</li>
 *   <li>role của client {@code keycloak.resource} (claim {@code resource_access.<client>.roles}) → {@code ROLE_xxx}.</li>
 * </ul>
 */
@Component
public class JwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String CLAIM_RESOURCE_ACCESS = "resource_access";
    private static final String CLAIM_ROLES = "roles";
    private static final String ROLE_PREFIX = "ROLE_";

    private final JwtGrantedAuthoritiesConverter jwtGrantedAuthoritiesConverter =
            new JwtGrantedAuthoritiesConverter();

    @Value("${keycloak.principal-attribute:}")
    private String principalAttribute;
    @Value("${keycloak.resource}")
    private String resourceId;

    @Override
    public AbstractAuthenticationToken convert(@NonNull Jwt jwt) {
        Collection<GrantedAuthority> authorities = Stream.concat(
                this.jwtGrantedAuthoritiesConverter.convert(jwt).stream(),
                this.extractResourceRoles(jwt).stream()
        ).collect(Collectors.toSet());

        return new JwtAuthenticationToken(jwt, authorities, this.getPrincipalName(jwt));
    }

    private String getPrincipalName(Jwt jwt) {
        String claimName = this.principalAttribute == null || this.principalAttribute.isBlank()
                ? JwtClaimNames.SUB
                : this.principalAttribute;
        return jwt.getClaimAsString(claimName);
    }

    @SuppressWarnings("unchecked")
    private Collection<? extends GrantedAuthority> extractResourceRoles(Jwt jwt) {
        Map<String, Object> resourceAccess = jwt.getClaim(CLAIM_RESOURCE_ACCESS);
        if (resourceAccess == null || !(resourceAccess.get(this.resourceId) instanceof Map<?, ?> resource)) {
            return Set.of();
        }
        if (!(resource.get(CLAIM_ROLES) instanceof Collection<?> roles)) {
            return Set.of();
        }
        return ((Collection<String>) roles).stream()
                .map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role))
                .collect(Collectors.toSet());
    }
}
