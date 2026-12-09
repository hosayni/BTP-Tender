package ma.btptender.config;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import ma.btptender.entreprise.entity.RoleUtilisateur;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Convertit un JWT Keycloak en {@link JwtAuthenticationToken} en extrayant les rôles
 * depuis {@code realm_access.roles} et {@code resource_access.<client>.roles}.
 */
@Component
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String REALM_ACCESS = "realm_access";
    private static final String RESOURCE_ACCESS = "resource_access";
    private static final String ROLES = "roles";

    private final String clientId;

    public KeycloakJwtAuthenticationConverter(
            @Value("${btp.security.keycloak-client-id:}") String clientId) {
        this.clientId = clientId;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new HashSet<>();
        extractRolesFromClaimMap(jwt.getClaimAsMap(REALM_ACCESS), authorities);
        extractResourceAccessRoles(jwt.getClaimAsMap(RESOURCE_ACCESS), authorities);
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }

    private void extractResourceAccessRoles(
            Map<String, Object> resourceAccess, Set<GrantedAuthority> authorities) {
        if (resourceAccess == null || resourceAccess.isEmpty()) {
            return;
        }
        if (clientId != null && !clientId.isBlank()) {
            Object clientEntry = resourceAccess.get(clientId);
            if (clientEntry instanceof Map<?, ?> clientMap) {
                extractRolesFromRawMap(clientMap, authorities);
            }
            return;
        }
        for (Object clientEntry : resourceAccess.values()) {
            if (clientEntry instanceof Map<?, ?> clientMap) {
                extractRolesFromRawMap(clientMap, authorities);
            }
        }
    }

    private void extractRolesFromClaimMap(
            Map<String, Object> accessMap, Set<GrantedAuthority> authorities) {
        if (accessMap == null) {
            return;
        }
        extractRolesFromRawMap(accessMap, authorities);
    }

    private void extractRolesFromRawMap(Map<?, ?> accessMap, Set<GrantedAuthority> authorities) {
        Object rolesObj = accessMap.get(ROLES);
        if (!(rolesObj instanceof Collection<?> roles)) {
            return;
        }
        for (Object roleObj : roles) {
            if (roleObj instanceof String roleName) {
                RoleUtilisateur matched = parseRole(roleName);
                if (matched != null) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + matched.name()));
                }
            }
        }
    }

    private RoleUtilisateur parseRole(String roleName) {
        for (RoleUtilisateur role : RoleUtilisateur.values()) {
            if (role.name().equalsIgnoreCase(roleName.trim())) {
                return role;
            }
        }
        return null;
    }
}
