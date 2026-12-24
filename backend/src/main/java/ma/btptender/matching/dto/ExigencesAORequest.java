package ma.btptender.matching.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;

/**
 * Exigences saisies manuellement pour compléter les champs structurés absents de {@code AppelOffre},
 * en attendant l'intégration du flux d'extraction IA.
 */
public record ExigencesAORequest(
        List<@NotBlank(message = "Chaque qualification requise doit être non vide") String> qualificationsRequises,

        @PositiveOrZero(message = "La capacité financière minimale doit être positive ou nulle")
        BigDecimal capaciteFinanciereMin,

        @PositiveOrZero(message = "La caution provisoire doit être positive ou nulle")
        BigDecimal cautionProvisoire,

        List<@NotBlank(message = "Chaque pièce exigée doit être non vide") String> piecesExigees
) {
}
