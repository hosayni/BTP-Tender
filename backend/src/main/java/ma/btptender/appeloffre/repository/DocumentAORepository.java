package ma.btptender.appeloffre.repository;

import java.util.List;
import ma.btptender.appeloffre.entity.DocumentAO;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentAORepository extends JpaRepository<DocumentAO, Long> {

    List<DocumentAO> findByAppelOffreId(Long appelOffreId);
}
