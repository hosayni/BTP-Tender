package ma.btptender.matching.repository;

import java.util.List;
import java.util.Optional;
import ma.btptender.matching.entity.ResultatMatching;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResultatMatchingRepository extends JpaRepository<ResultatMatching, Long> {

    List<ResultatMatching> findByEntrepriseIdOrderByDateAnalyseDesc(Long entrepriseId);

    Optional<ResultatMatching> findByIdAndEntrepriseId(Long id, Long entrepriseId);

    List<ResultatMatching> findByEntrepriseIdAndAppelOffreIdOrderByDateAnalyseDesc(
            Long entrepriseId, Long appelOffreId);
}
