package ma.btptender.entreprise.service;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import ma.btptender.config.TenantUserLookup;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.Utilisateur;
import ma.btptender.entreprise.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implémentation base de données de {@link TenantUserLookup} à partir de {@link UtilisateurRepository}.
 */
@Service
@RequiredArgsConstructor
public class DatabaseTenantUserLookup implements TenantUserLookup {

    private final UtilisateurRepository utilisateurRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> findEntrepriseIdByKeycloakId(String keycloakId) {
        if (keycloakId == null || keycloakId.isBlank()) {
            return Optional.empty();
        }
        return utilisateurRepository.findByKeycloakId(keycloakId)
                .map(Utilisateur::getEntreprise)
                .map(Entreprise::getId);
    }
}
