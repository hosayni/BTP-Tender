package ma.btptender.entreprise.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import ma.btptender.entreprise.entity.StatutDocument;

public record DocumentEntrepriseRequest(
        @NotBlank(message = "Le type de document est obligatoire")
        String typeDocument,

        @NotBlank(message = "L'URL ou référence du document est obligatoire")
        String fichierUrl,

        LocalDate dateExpiration,

        StatutDocument statut
) {
}
