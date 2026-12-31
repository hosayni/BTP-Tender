package ma.btptender.notification.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.config.TenantSecurityService;
import ma.btptender.notification.dto.NotificationResponse;
import ma.btptender.notification.dto.VerificationAlertesResponse;
import ma.btptender.notification.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Alertes d'échéances AO et d'expiration de documents")
public class NotificationController {

    private final NotificationService notificationService;
    private final TenantSecurityService tenantSecurityService;

    @GetMapping
    @PreAuthorize("@tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
    @Operation(summary = "Lister les notifications d'une entreprise")
    public ResponseEntity<List<NotificationResponse>> lister(@RequestParam Long entrepriseId) {
        return ResponseEntity.ok(notificationService.listerPourEntreprise(entrepriseId));
    }

    @PatchMapping("/{id}/lue")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Marquer une notification comme lue")
    public ResponseEntity<NotificationResponse> marquerCommeLue(
            @PathVariable Long id,
            Authentication authentication) {
        NotificationResponse existing = notificationService.getById(id);
        if (!tenantSecurityService.canAccessEntreprise(existing.entrepriseId(), authentication)) {
            throw new AccessDeniedException("Accès refusé à la notification de cette entreprise.");
        }
        return ResponseEntity.ok(notificationService.marquerCommeLue(id));
    }

    @PostMapping("/verifier-alertes")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Déclencher manuellement la vérification des alertes AO et documents")
    public ResponseEntity<VerificationAlertesResponse> verifierAlertes() {
        int created = notificationService.verifierAlertes();
        return ResponseEntity.ok(new VerificationAlertesResponse(created, LocalDateTime.now()));
    }
}
