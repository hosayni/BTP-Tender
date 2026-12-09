package ma.btptender.entreprise.dto;

import java.math.BigDecimal;
import java.util.List;

public record EntrepriseResponse(
        Long id,
        String raisonSociale,
        String secteurActivite,
        String localisation,
        List<String> qualifications,
        BigDecimal capaciteFinanciere,
        int nombreDocumentsValides
) {
}
