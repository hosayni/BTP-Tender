package ma.btptender.appeloffre.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateDocumentRequest(
        @NotBlank(message = "Le nom du fichier est obligatoire")
        String nomFichier,

        @NotBlank(message = "Le type du document est obligatoire")
        String type,

        boolean estScanne,

        String texteExtrait
) {
}
