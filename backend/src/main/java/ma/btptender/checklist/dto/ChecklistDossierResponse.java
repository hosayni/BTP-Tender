package ma.btptender.checklist.dto;

import java.time.LocalDateTime;
import java.util.List;
import ma.btptender.checklist.entity.StatutDossier;

public record ChecklistDossierResponse(
        Long id,
        Long entrepriseId,
        Long appelOffreId,
        LocalDateTime dateCreation,
        int tauxAvancement,
        StatutDossier statutDossier,
        List<ChecklistItemDto> items
) {
}
