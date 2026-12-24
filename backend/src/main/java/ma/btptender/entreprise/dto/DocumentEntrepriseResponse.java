package ma.btptender.entreprise.dto;

import java.time.LocalDate;
import ma.btptender.entreprise.entity.StatutDocument;

public record DocumentEntrepriseResponse(
        Long id,
        Long entrepriseId,
        String typeDocument,
        String fichierUrl,
        LocalDate dateExpiration,
        StatutDocument statut,
        boolean expire
) {
}
