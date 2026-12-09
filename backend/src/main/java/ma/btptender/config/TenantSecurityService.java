package ma.btptender.config;

import java.util.Objects;
import java.util.Optional;
import ma.btptender.entreprise.entity.RoleUtilisateur;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

/**
 * Service de contrôle d'isolation multi-tenant basé sur le {@code sub} Keycloak
 * et la correspondance enregistrée en base de données.
 */
@Service("tenantSecurity")
public class TenantSecurityService {

    private static final String PLATFORM_ADMIN_AUTHORITY = "ROLE_" + RoleUtilisateur.ADMIN_PLATEFORME.name();
    private static final String ENTREPRISE_ID_CLAIM = "entreprise_id";

    private final ObjectProvider<TenantUserLookup> tenantUserLookupProvider;

    public TenantSecurityService(ObjectProvider<TenantUserLookup> tenantUserLookupProvider) {
        this.tenantUserLookupProvider = tenantUserLookupProvider;
    }

    public boolean isPlatformAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(auth -> PLATFORM_ADMIN_AUTHORITY.equals(auth.getAuthority()));
    }

    public boolean canAccessEntreprise(Long entrepriseId, Authentication authentication) {
        if (entrepriseId == null || authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        if (isPlatformAdmin(authentication)) {
            return true;
        }
        if (!(authentication.getPrincipal() instanceof Jwt jwt)) {
            return false;
        }
        String keycloakId = jwt.getSubject();
        if (keycloakId == null || keycloakId.isBlank()) {
            return false;
        }

        TenantUserLookup lookup = tenantUserLookupProvider.getIfAvailable();
        if (lookup == null) {
            return false;
        }

        Optional<Long> dbEntrepriseId = lookup.findEntrepriseIdByKeycloakId(keycloakId);
        if (dbEntrepriseId.isEmpty()) {
            return false;
        }

        if (jwt.hasClaim(ENTREPRISE_ID_CLAIM)) {
            Long claimEntrepriseId = parseEntrepriseIdClaim(jwt.getClaim(ENTREPRISE_ID_CLAIM));
            if (claimEntrepriseId == null || !Objects.equals(claimEntrepriseId, dbEntrepriseId.get())) {
                return false;
            }
        }

        return Objects.equals(dbEntrepriseId.get(), entrepriseId);
    }

    private Long parseEntrepriseIdClaim(Object rawClaim) {
        if (rawClaim instanceof Number number) {
            return number.longValue();
        }
        if (rawClaim instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }
}
