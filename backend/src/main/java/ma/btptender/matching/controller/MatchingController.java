package ma.btptender.matching.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.matching.dto.ExigencesAORequest;
import ma.btptender.matching.dto.ResultatMatchingResponse;
import ma.btptender.matching.service.MatchingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matching")
@RequiredArgsConstructor
@Tag(name = "Matching", description = "Évaluation de compatibilité entre entreprises BTP et appels d'offres")
public class MatchingController {

    private final MatchingService matchingService;

    @PostMapping("/{entrepriseId}/{aoId}")
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Analyser la compatibilité entre une entreprise et un appel d'offres")
    public ResponseEntity<ResultatMatchingResponse> analyser(
            @PathVariable Long entrepriseId,
            @PathVariable Long aoId,
            @Valid @RequestBody(required = false) ExigencesAORequest exigences) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(matchingService.analyser(entrepriseId, aoId, exigences));
    }

    @GetMapping("/entreprises/{entrepriseId}")
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Consulter l'historique des analyses de matching d'une entreprise")
    public ResponseEntity<List<ResultatMatchingResponse>> listByEntreprise(@PathVariable Long entrepriseId) {
        return ResponseEntity.ok(matchingService.listByEntreprise(entrepriseId));
    }

    @GetMapping("/entreprises/{entrepriseId}/{matchingId}")
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Consulter le détail d'un résultat de matching d'une entreprise")
    public ResponseEntity<ResultatMatchingResponse> getById(
            @PathVariable Long entrepriseId,
            @PathVariable Long matchingId) {
        return ResponseEntity.ok(matchingService.getByIdAndEntreprise(matchingId, entrepriseId));
    }
}
