package ma.btptender.entreprise.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.btptender.entreprise.entity.RoleUtilisateur;

public record UtilisateurRequest(
        @NotBlank(message = "L'identifiant Keycloak (sub) est obligatoire")
        String keycloakId,

        @NotBlank(message = "Le nom est obligatoire")
        String nom,

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "L'email doit être valide")
        String email,

        @NotNull(message = "Le rôle est obligatoire")
        RoleUtilisateur role
) {
}
