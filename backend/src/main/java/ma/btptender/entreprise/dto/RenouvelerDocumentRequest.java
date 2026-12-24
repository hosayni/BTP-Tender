package ma.btptender.entreprise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record RenouvelerDocumentRequest(
        @NotBlank(message = "La nouvelle URL du document est obligatoire")
        String nouvelleUrl,

        @NotNull(message = "La nouvelle date d'expiration est obligatoire")
        LocalDate nouvelleDateExpiration
) {
}
