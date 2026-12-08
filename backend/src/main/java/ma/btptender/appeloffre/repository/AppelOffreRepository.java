package ma.btptender.appeloffre.repository;

import java.util.Optional;
import ma.btptender.appeloffre.entity.AppelOffre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AppelOffreRepository
        extends JpaRepository<AppelOffre, Long>, JpaSpecificationExecutor<AppelOffre> {

    Optional<AppelOffre> findByReference(String reference);

    boolean existsByReference(String reference);
}
