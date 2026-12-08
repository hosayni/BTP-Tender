package ma.btptender.appeloffre.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AppelOffreResponse(
        Long id,
        String reference,
        String objet,
        String organisme,
        String secteur,
        String localisation,
        LocalDateTime dateLimite,
        boolean ouvert,
        List<DocumentAODto> documents
) {
}
