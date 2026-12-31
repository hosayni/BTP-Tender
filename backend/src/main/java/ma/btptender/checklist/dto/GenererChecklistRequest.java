package ma.btptender.checklist.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record GenererChecklistRequest(
        @NotNull(message = "L'identifiant de l'entreprise est obligatoire")
        Long entrepriseId,

        @NotNull(message = "L'identifiant de l'appel d'offres est obligatoire")
        Long appelOffreId,

        List<String> piecesExigees
) {
}
