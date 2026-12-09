package ma.btptender.entreprise.dto;

import ma.btptender.entreprise.entity.RoleUtilisateur;

public record UtilisateurResponse(
        Long id,
        String keycloakId,
        String nom,
        String email,
        RoleUtilisateur role,
        Long entrepriseId
) {
}
