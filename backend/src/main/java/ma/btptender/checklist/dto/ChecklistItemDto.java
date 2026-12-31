package ma.btptender.checklist.dto;

import ma.btptender.checklist.entity.StatutItemChecklist;

public record ChecklistItemDto(
        Long id,
        String nomPiece,
        StatutItemChecklist statut,
        Long documentEntrepriseId
) {
}
