package ma.btptender.entreprise.repository;

import java.util.List;
import java.util.Optional;
import ma.btptender.entreprise.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByKeycloakId(String keycloakId);

    Optional<Utilisateur> findByIdAndEntrepriseId(Long id, Long entrepriseId);

    List<Utilisateur> findByEntrepriseId(Long entrepriseId);

    boolean existsByKeycloakId(String keycloakId);

    boolean existsByEmail(String email);
}
