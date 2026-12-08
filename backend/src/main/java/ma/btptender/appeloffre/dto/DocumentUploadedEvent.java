package ma.btptender.appeloffre.dto;

import java.time.LocalDateTime;

public record DocumentUploadedEvent(
        Long appelOffreId,
        String reference,
        Long documentId,
        String nomFichier,
        String type,
        boolean estScanne,
        LocalDateTime uploadedAt
) {
}
