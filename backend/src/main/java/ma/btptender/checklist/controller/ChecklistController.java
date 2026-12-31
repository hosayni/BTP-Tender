package ma.btptender.checklist.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.checklist.dto.ChecklistDossierResponse;
import ma.btptender.checklist.dto.GenererChecklistRequest;
import ma.btptender.checklist.service.ChecklistService;
import ma.btptender.config.TenantSecurityService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checklists")
@RequiredArgsConstructor
@Tag(name = "Checklists", description = "Génération et suivi des checklists de soumission")
public class ChecklistController {

    private final ChecklistService checklistService;
    private final TenantSecurityService tenantSecurityService;

    @PostMapping("/generer")
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#request.entrepriseId(), authentication)")
    @Operation(summary = "Générer une checklist de soumission pour une entreprise et un appel d'offres")
    public ResponseEntity<ChecklistDossierResponse> generer(
            @Valid @RequestBody GenererChecklistRequest request) {
        ChecklistDossierResponse created = checklistService.genererChecklist(
                request.entrepriseId(),
                request.appelOffreId(),
                request.piecesExigees());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/entreprises/{entrepriseId}")
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Lister les checklists d'une entreprise")
    public ResponseEntity<List<ChecklistDossierResponse>> listerParEntreprise(@PathVariable Long entrepriseId) {
        return ResponseEntity.ok(checklistService.listerParEntreprise(entrepriseId));
    }

    @GetMapping("/{checklistId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Consulter une checklist par identifiant")
    public ResponseEntity<ChecklistDossierResponse> getById(
            @PathVariable Long checklistId,
            Authentication authentication) {
        ChecklistDossierResponse checklist = checklistService.getById(checklistId);
        verifyTenantAccess(checklist.entrepriseId(), authentication);
        return ResponseEntity.ok(checklist);
    }

    @PatchMapping("/{checklistId}/items/{itemId}/prete")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Marquer une pièce comme prête et recalculer le taux d'avancement")
    public ResponseEntity<ChecklistDossierResponse> marquerPiecePrete(
            @PathVariable Long checklistId,
            @PathVariable Long itemId,
            Authentication authentication) {
        ChecklistDossierResponse existing = checklistService.getById(checklistId);
        verifyTenantAccess(existing.entrepriseId(), authentication);
        return ResponseEntity.ok(checklistService.marquerPiecePrete(checklistId, itemId));
    }

    private void verifyTenantAccess(Long entrepriseId, Authentication authentication) {
        if (!tenantSecurityService.canAccessEntreprise(entrepriseId, authentication)) {
            throw new AccessDeniedException("Accès refusé à la checklist de cette entreprise.");
        }
    }
}
