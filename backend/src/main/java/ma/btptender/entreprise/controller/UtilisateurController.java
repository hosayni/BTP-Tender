package ma.btptender.entreprise.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.config.TenantSecurityService;
import ma.btptender.entreprise.dto.UtilisateurRequest;
import ma.btptender.entreprise.dto.UtilisateurResponse;
import ma.btptender.entreprise.service.UtilisateurService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/entreprises/{entrepriseId}/utilisateurs")
@RequiredArgsConstructor
@Tag(name = "Utilisateurs Entreprise", description = "Gestion des utilisateurs rattachés à une entreprise")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;
    private final TenantSecurityService tenantSecurityService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN_PLATEFORME') or (hasRole('ADMIN_ENTREPRISE') and @tenantSecurity.canAccessEntreprise(#entrepriseId, authentication))")
    @Operation(summary = "Lister les utilisateurs d'une entreprise")
    public ResponseEntity<List<UtilisateurResponse>> listUsers(@PathVariable Long entrepriseId) {
        return ResponseEntity.ok(utilisateurService.listByEntreprise(entrepriseId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN_PLATEFORME') or (hasRole('ADMIN_ENTREPRISE') and @tenantSecurity.canAccessEntreprise(#entrepriseId, authentication))")
    @Operation(summary = "Rattacher un utilisateur Keycloak à une entreprise")
    public ResponseEntity<UtilisateurResponse> createUser(
            @PathVariable Long entrepriseId,
            @Valid @RequestBody UtilisateurRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(utilisateurService.createForEntreprise(entrepriseId, request));
    }

    @PutMapping("/{userId}")
    @PreAuthorize("hasRole('ADMIN_PLATEFORME') or (hasRole('ADMIN_ENTREPRISE') and @tenantSecurity.canAccessEntreprise(#entrepriseId, authentication))")
    @Operation(summary = "Mettre à jour un utilisateur d'une entreprise")
    public ResponseEntity<UtilisateurResponse> updateUser(
            @PathVariable Long entrepriseId,
            @PathVariable Long userId,
            @Valid @RequestBody UtilisateurRequest request,
            Authentication authentication) {
        boolean isPlatformAdmin = tenantSecurityService.isPlatformAdmin(authentication);
        String actorKeycloakId = extractSubject(authentication);
        return ResponseEntity.ok(utilisateurService.updateForEntreprise(
                entrepriseId, userId, request, actorKeycloakId, isPlatformAdmin));
    }

    private String extractSubject(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        }
        return null;
    }
}
