package ma.btptender.config;

import java.util.Optional;

/**
 * Port de résolution de l'entreprise associée à un utilisateur Keycloak.
 * Implémenté par le module {@code entreprise} à partir de la base de données.
 */
public interface TenantUserLookup {

    Optional<Long> findEntrepriseIdByKeycloakId(String keycloakId);
}
