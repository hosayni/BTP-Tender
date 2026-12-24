package ma.btptender.entreprise.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import ma.btptender.entreprise.dto.UtilisateurRequest;
import ma.btptender.entreprise.dto.UtilisateurResponse;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.RoleUtilisateur;
import ma.btptender.entreprise.entity.Utilisateur;
import ma.btptender.entreprise.exception.DuplicateResourceException;
import ma.btptender.entreprise.exception.EntrepriseNotFoundException;
import ma.btptender.entreprise.exception.PrivilegeEscalationException;
import ma.btptender.entreprise.exception.UtilisateurNotFoundException;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import ma.btptender.entreprise.repository.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final EntrepriseRepository entrepriseRepository;

    @Transactional(readOnly = true)
    public List<UtilisateurResponse> listByEntreprise(Long entrepriseId) {
        if (!entrepriseRepository.existsById(entrepriseId)) {
            throw new EntrepriseNotFoundException(entrepriseId);
        }
        return utilisateurRepository.findByEntrepriseId(entrepriseId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public UtilisateurResponse createForEntreprise(Long entrepriseId, UtilisateurRequest request) {
        if (request.role() == RoleUtilisateur.ADMIN_PLATEFORME) {
            throw new PrivilegeEscalationException(
                    "L'attribution du rôle ADMIN_PLATEFORME est interdite via la gestion d'entreprise.");
        }

        Entreprise entreprise = entrepriseRepository.findById(entrepriseId)
                .orElseThrow(() -> new EntrepriseNotFoundException(entrepriseId));

        String keycloakId = request.keycloakId().trim();
        String email = request.email().trim().toLowerCase();

        if (utilisateurRepository.existsByKeycloakId(keycloakId)) {
            throw new DuplicateResourceException("Un utilisateur existe déjà avec cet identifiant Keycloak.");
        }
        if (utilisateurRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Un utilisateur existe déjà avec cet email.");
        }

        Utilisateur utilisateur = Utilisateur.builder()
                .keycloakId(keycloakId)
                .nom(request.nom().trim())
                .email(email)
                .role(request.role())
                .entreprise(entreprise)
                .build();

        return toResponse(utilisateurRepository.save(utilisateur));
    }

    @Transactional
    public UtilisateurResponse updateForEntreprise(
            Long entrepriseId,
            Long userId,
            UtilisateurRequest request,
            String actorKeycloakId,
            boolean isPlatformAdmin) {
        if (request.role() == RoleUtilisateur.ADMIN_PLATEFORME) {
            throw new PrivilegeEscalationException(
                    "L'attribution du rôle ADMIN_PLATEFORME est interdite via la gestion d'entreprise.");
        }

        Utilisateur utilisateur = utilisateurRepository.findByIdAndEntrepriseId(userId, entrepriseId)
                .orElseThrow(() -> new UtilisateurNotFoundException(userId, entrepriseId));

        if (!isPlatformAdmin
                && actorKeycloakId != null
                && actorKeycloakId.equals(utilisateur.getKeycloakId())
                && request.role() != utilisateur.getRole()) {
            throw new PrivilegeEscalationException(
                    "Un utilisateur ne peut pas modifier son propre rôle.");
        }

        String newKeycloakId = request.keycloakId().trim();
        if (!newKeycloakId.equals(utilisateur.getKeycloakId())
                && utilisateurRepository.existsByKeycloakId(newKeycloakId)) {
            throw new DuplicateResourceException("Un utilisateur existe déjà avec cet identifiant Keycloak.");
        }

        String newEmail = request.email().trim().toLowerCase();
        if (!newEmail.equals(utilisateur.getEmail())
                && utilisateurRepository.existsByEmail(newEmail)) {
            throw new DuplicateResourceException("Un utilisateur existe déjà avec cet email.");
        }

        utilisateur.setKeycloakId(newKeycloakId);
        utilisateur.setNom(request.nom().trim());
        utilisateur.setEmail(newEmail);
        utilisateur.setRole(request.role());

        return toResponse(utilisateurRepository.save(utilisateur));
    }

    private UtilisateurResponse toResponse(Utilisateur user) {
        return new UtilisateurResponse(
                user.getId(),
                user.getKeycloakId(),
                user.getNom(),
                user.getEmail(),
                user.getRole(),
                user.getEntreprise() != null ? user.getEntreprise().getId() : null);
    }
}
