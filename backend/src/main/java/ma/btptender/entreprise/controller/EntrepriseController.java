package ma.btptender.entreprise.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.config.TenantSecurityService;
import ma.btptender.entreprise.dto.EntrepriseRequest;
import ma.btptender.entreprise.dto.EntrepriseResponse;
import ma.btptender.entreprise.service.EntrepriseService;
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
@RequestMapping("/api/entreprises")
@RequiredArgsConstructor
@Tag(name = "Entreprises", description = "Gestion des profils d'entreprises BTP et isolation multi-tenant")
public class EntrepriseController {

    private final EntrepriseService entrepriseService;
    private final TenantSecurityService tenantSecurityService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Lister les entreprises accessibles à l'utilisateur connecté")
    public ResponseEntity<List<EntrepriseResponse>> listAccessible(Authentication authentication) {
        boolean isPlatformAdmin = tenantSecurityService.isPlatformAdmin(authentication);
        String keycloakId = extractSubject(authentication);
        return ResponseEntity.ok(entrepriseService.listAccessible(keycloakId, isPlatformAdmin));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#id, authentication)")
    @Operation(summary = "Consulter le profil d'une entreprise")
    public ResponseEntity<EntrepriseResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(entrepriseService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN_PLATEFORME')")
    @Operation(summary = "Créer une nouvelle entreprise (réservé à ADMIN_PLATEFORME)")
    public ResponseEntity<EntrepriseResponse> create(@Valid @RequestBody EntrepriseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(entrepriseService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN_PLATEFORME') or (hasRole('ADMIN_ENTREPRISE') and @tenantSecurity.canAccessEntreprise(#id, authentication))")
    @Operation(summary = "Mettre à jour le profil d'une entreprise")
    public ResponseEntity<EntrepriseResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody EntrepriseRequest request) {
        return ResponseEntity.ok(entrepriseService.update(id, request));
    }

    private String extractSubject(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        }
        return null;
    }
}
