package ma.btptender.entreprise.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentEntrepriseRepository extends JpaRepository<DocumentEntreprise, Long> {

    List<DocumentEntreprise> findByEntrepriseId(Long entrepriseId);

    Optional<DocumentEntreprise> findByIdAndEntrepriseId(Long id, Long entrepriseId);

    @Query("SELECT COUNT(d) FROM DocumentEntreprise d "
            + "WHERE d.entreprise.id = :entrepriseId "
            + "AND d.statut = :statut "
            + "AND (d.dateExpiration IS NULL OR d.dateExpiration >= :dateRef)")
    long countValidDocuments(
            @Param("entrepriseId") Long entrepriseId,
            @Param("statut") StatutDocument statut,
            @Param("dateRef") LocalDate dateRef);
}
