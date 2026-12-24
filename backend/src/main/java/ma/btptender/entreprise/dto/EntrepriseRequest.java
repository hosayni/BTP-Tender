package ma.btptender.entreprise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;

public record EntrepriseRequest(
        @NotBlank(message = "La raison sociale est obligatoire")
        String raisonSociale,

        @NotBlank(message = "Le secteur d'activité est obligatoire")
        String secteurActivite,

        @NotBlank(message = "La localisation est obligatoire")
        String localisation,

        List<@NotBlank(message = "Chaque qualification doit être non vide") String> qualifications,

        @PositiveOrZero(message = "La capacité financière doit être positive ou nulle")
        BigDecimal capaciteFinanciere
) {
}
