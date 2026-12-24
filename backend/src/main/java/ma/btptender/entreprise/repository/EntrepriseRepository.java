package ma.btptender.entreprise.repository;

import ma.btptender.entreprise.entity.Entreprise;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntrepriseRepository extends JpaRepository<Entreprise, Long> {
}
