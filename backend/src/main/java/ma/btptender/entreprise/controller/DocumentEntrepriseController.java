package ma.btptender.entreprise.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.entreprise.dto.DocumentEntrepriseRequest;
import ma.btptender.entreprise.dto.DocumentEntrepriseResponse;
import ma.btptender.entreprise.dto.RenouvelerDocumentRequest;
import ma.btptender.entreprise.service.DocumentEntrepriseService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/entreprises/{entrepriseId}/documents")
@RequiredArgsConstructor
@Tag(name = "Documents Entreprise", description = "Gestion des documents administratifs et qualifications d'une entreprise")
public class DocumentEntrepriseController {

    private final DocumentEntrepriseService documentEntrepriseService;

    @GetMapping
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Lister les documents d'une entreprise")
    public ResponseEntity<List<DocumentEntrepriseResponse>> listDocuments(
            @PathVariable Long entrepriseId,
            @RequestParam(defaultValue = "false") boolean validesUniquement) {
        return ResponseEntity.ok(documentEntrepriseService.listByEntreprise(entrepriseId, validesUniquement));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN_PLATEFORME', 'ADMIN_ENTREPRISE', 'RESP_TECHNIQUE', 'RESP_ADMIN_FINANCIER') "
            + "and @tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Ajouter une référence de document à une entreprise")
    public ResponseEntity<DocumentEntrepriseResponse> addDocument(
            @PathVariable Long entrepriseId,
            @Valid @RequestBody DocumentEntrepriseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(documentEntrepriseService.addDocument(entrepriseId, request));
    }

    @PatchMapping("/{docId}/renouveler")
    @PreAuthorize("hasAnyRole('ADMIN_PLATEFORME', 'ADMIN_ENTREPRISE', 'RESP_TECHNIQUE', 'RESP_ADMIN_FINANCIER') "
            + "and @tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Renouveler un document expiré ou à renouveler")
    public ResponseEntity<DocumentEntrepriseResponse> renouvelerDocument(
            @PathVariable Long entrepriseId,
            @PathVariable Long docId,
            @Valid @RequestBody RenouvelerDocumentRequest request) {
        return ResponseEntity.ok(documentEntrepriseService.renouveler(entrepriseId, docId, request));
    }

    @DeleteMapping("/{docId}")
    @PreAuthorize("hasAnyRole('ADMIN_PLATEFORME', 'ADMIN_ENTREPRISE', 'RESP_ADMIN_FINANCIER') "
            + "and @tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Supprimer un document d'entreprise")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable Long entrepriseId,
            @PathVariable Long docId) {
        documentEntrepriseService.delete(entrepriseId, docId);
        return ResponseEntity.noContent().build();
    }
}
