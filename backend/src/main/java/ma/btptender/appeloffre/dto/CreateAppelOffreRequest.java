package ma.btptender.appeloffre.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

public record CreateAppelOffreRequest(
        @NotBlank(message = "La référence de l'appel d'offres est obligatoire")
        String reference,

        @NotBlank(message = "L'objet de l'appel d'offres est obligatoire")
        String objet,

        @NotBlank(message = "L'organisme est obligatoire")
        String organisme,

        @NotBlank(message = "Le secteur est obligatoire")
        String secteur,

        @NotBlank(message = "La localisation est obligatoire")
        String localisation,

        @NotNull(message = "La date limite est obligatoire")
        LocalDateTime dateLimite,

        @Valid
        List<CreateDocumentRequest> documents
) {
}
