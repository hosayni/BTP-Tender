package ma.btptender.notification.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.btptender.appeloffre.entity.AppelOffre;
import ma.btptender.appeloffre.repository.AppelOffreRepository;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.repository.DocumentEntrepriseRepository;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import ma.btptender.notification.dto.NotificationResponse;
import ma.btptender.notification.entity.Notification;
import ma.btptender.notification.entity.TypeNotification;
import ma.btptender.notification.exception.NotificationNotFoundException;
import ma.btptender.notification.repository.NotificationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final NotificationRepository notificationRepository;
    private final AppelOffreRepository appelOffreRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final DocumentEntrepriseRepository documentEntrepriseRepository;

    @Transactional
    public NotificationResponse creerNotification(
            Long entrepriseId,
            Long utilisateurId,
            TypeNotification type,
            String message,
            boolean critique) {
        Notification notification = Notification.builder()
                .entrepriseId(entrepriseId)
                .utilisateurId(utilisateurId)
                .type(type)
                .message(message)
                .dateEnvoi(LocalDateTime.now())
                .lue(false)
                .critique(critique)
                .build();
        return toResponse(notificationRepository.save(notification));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listerPourEntreprise(Long entrepriseId) {
        return notificationRepository.findByEntrepriseIdOrderByDateEnvoiDesc(entrepriseId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public NotificationResponse getById(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));
        return toResponse(notification);
    }

    @Transactional
    public NotificationResponse marquerCommeLue(Long id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new NotificationNotFoundException(id));
        notification.setLue(true);
        return toResponse(notificationRepository.save(notification));
    }

    @Scheduled(cron = "0 0 8 * * *")
    @Transactional
    public void verifierAlertesPlanifiees() {
        int created = verifierAlertes();
        log.info("Vérification planifiée des alertes terminée ({} notifications créées)", created);
    }

    @Transactional
    public int verifierAlertes() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        int created = 0;

        List<Entreprise> entreprises = entrepriseRepository.findAll();
        List<AppelOffre> appelsOffres = appelOffreRepository.findAll();

        LocalDateTime aoHorizon = now.plusDays(7);
        LocalDateTime aoCriticalHorizon = now.plusDays(3);

        for (AppelOffre ao : appelsOffres) {
            LocalDateTime deadline = ao.getDateLimite();
            if (deadline == null || !deadline.isAfter(now) || deadline.isAfter(aoHorizon)) {
                continue;
            }
            boolean critique = !deadline.isAfter(aoCriticalHorizon);
            String message = "Échéance proche pour l'AO " + ao.getReference()
                    + " (" + ao.getObjet() + ") — date limite : "
                    + deadline.format(DATE_TIME_FORMAT);

            for (Entreprise entreprise : entreprises) {
                if (creerSiAbsente(entreprise.getId(), TypeNotification.ECHEANCE_AO, message, critique, now)) {
                    created++;
                }
            }
        }

        LocalDate docHorizon = today.plusDays(15);
        LocalDate docCriticalHorizon = today.plusDays(5);
        List<DocumentEntreprise> documents = documentEntrepriseRepository.findAll();

        for (DocumentEntreprise doc : documents) {
            if (doc.getEntreprise() == null || doc.getEntreprise().getId() == null) {
                continue;
            }
            Long entrepriseId = doc.getEntreprise().getId();
            LocalDate dateExpiration = doc.getDateExpiration();

            boolean expired = doc.estExpire(today) || doc.getStatut() == StatutDocument.EXPIRE;
            if (expired) {
                String dateText = dateExpiration != null ? dateExpiration.format(DATE_FORMAT) : "inconnue";
                String message = "Document expiré : " + doc.getTypeDocument()
                        + " (expiré le " + dateText + "). Renouvellement requis.";
                if (creerSiAbsente(entrepriseId, TypeNotification.EXPIRATION_DOCUMENT, message, true, now)) {
                    created++;
                }
            } else if (dateExpiration != null && !dateExpiration.isAfter(docHorizon)) {
                boolean critique = !dateExpiration.isAfter(docCriticalHorizon);
                String message = "Expiration prochaine du document : " + doc.getTypeDocument()
                        + " (expire le " + dateExpiration.format(DATE_FORMAT) + ").";
                if (creerSiAbsente(entrepriseId, TypeNotification.EXPIRATION_DOCUMENT, message, critique, now)) {
                    created++;
                }
            }
        }

        return created;
    }

    private boolean creerSiAbsente(
            Long entrepriseId,
            TypeNotification type,
            String message,
            boolean critique,
            LocalDateTime now) {
        if (notificationRepository.existsByEntrepriseIdAndTypeAndMessage(entrepriseId, type, message)) {
            return false;
        }
        Notification notification = Notification.builder()
                .entrepriseId(entrepriseId)
                .type(type)
                .message(message)
                .dateEnvoi(now)
                .lue(false)
                .critique(critique)
                .build();
        notificationRepository.save(notification);
        return true;
    }

    private NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getUtilisateurId(),
                notification.getEntrepriseId(),
                notification.getType(),
                notification.getMessage(),
                notification.getDateEnvoi(),
                notification.isLue(),
                notification.isCritique());
    }
}
