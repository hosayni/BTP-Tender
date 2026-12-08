package ma.btptender.appeloffre.repository;

import java.time.LocalDateTime;
import java.util.Locale;
import ma.btptender.appeloffre.entity.AppelOffre;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public final class AppelOffreSpecifications {

    private AppelOffreSpecifications() {
    }

    public static Specification<AppelOffre> hasSecteur(String secteur) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(secteur)) {
                return null;
            }
            return cb.equal(cb.lower(root.get("secteur")), secteur.trim().toLowerCase(Locale.ROOT));
        };
    }

    public static Specification<AppelOffre> hasLocalisation(String localisation) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(localisation)) {
                return null;
            }
            return cb.equal(cb.lower(root.get("localisation")), localisation.trim().toLowerCase(Locale.ROOT));
        };
    }

    public static Specification<AppelOffre> containsMotCle(String motCle) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(motCle)) {
                return null;
            }
            String pattern = "%" + motCle.trim().toLowerCase(Locale.ROOT) + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("reference")), pattern),
                    cb.like(cb.lower(root.get("objet")), pattern),
                    cb.like(cb.lower(root.get("organisme")), pattern));
        };
    }

    public static Specification<AppelOffre> ouvertUniquement(Boolean ouvertUniquement, LocalDateTime now) {
        return (root, query, cb) -> {
            if (!Boolean.TRUE.equals(ouvertUniquement)) {
                return null;
            }
            return cb.greaterThan(root.get("dateLimite"), now);
        };
    }

    public static Specification<AppelOffre> withFilters(
            String secteur, String localisation, String motCle, Boolean ouvertUniquement, LocalDateTime now) {
        return Specification.where(hasSecteur(secteur))
                .and(hasLocalisation(localisation))
                .and(containsMotCle(motCle))
                .and(ouvertUniquement(ouvertUniquement, now));
    }
}
