package ma.btptender.checklist.repository;

import java.util.List;
import java.util.Optional;
import ma.btptender.checklist.entity.ChecklistDossier;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChecklistDossierRepository extends JpaRepository<ChecklistDossier, Long> {

    List<ChecklistDossier> findByEntrepriseIdOrderByDateCreationDesc(Long entrepriseId);

    Optional<ChecklistDossier> findByEntrepriseIdAndAppelOffreId(Long entrepriseId, Long appelOffreId);

    Optional<ChecklistDossier> findByIdAndEntrepriseId(Long id, Long entrepriseId);
}
