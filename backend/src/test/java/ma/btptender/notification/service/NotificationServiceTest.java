package ma.btptender.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private AppelOffreRepository appelOffreRepository;

    @Mock
    private EntrepriseRepository entrepriseRepository;

    @Mock
    private DocumentEntrepriseRepository documentEntrepriseRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void creerNotification_shouldPersistAndReturnResponse() {
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(1L);
            return n;
        });

        NotificationResponse response = notificationService.creerNotification(
                10L, 5L, TypeNotification.NOUVEL_AO, "Nouvel AO publié", false);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.entrepriseId()).isEqualTo(10L);
        assertThat(response.utilisateurId()).isEqualTo(5L);
        assertThat(response.type()).isEqualTo(TypeNotification.NOUVEL_AO);
        assertThat(response.lue()).isFalse();
        assertThat(response.critique()).isFalse();
    }

    @Test
    void marquerCommeLue_shouldSetLueTrue() {
        Notification notification = Notification.builder()
                .id(7L)
                .entrepriseId(10L)
                .type(TypeNotification.ECHEANCE_AO)
                .message("Échéance")
                .dateEnvoi(LocalDateTime.now())
                .lue(false)
                .critique(true)
                .build();

        when(notificationRepository.findById(7L)).thenReturn(Optional.of(notification));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationResponse updated = notificationService.marquerCommeLue(7L);

        assertThat(updated.lue()).isTrue();
        verify(notificationRepository).save(notification);
    }

    @Test
    void marquerCommeLue_whenMissing_shouldThrow() {
        when(notificationRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.marquerCommeLue(404L))
                .isInstanceOf(NotificationNotFoundException.class);
    }

    @Test
    void verifierAlertes_shouldDetectDueAoAndExpiringDocumentsWithoutOutOfRangeItems() {
        Entreprise entreprise = Entreprise.builder().id(10L).raisonSociale("Atlas BTP").build();

        AppelOffre aoProche = AppelOffre.builder()
                .id(1L)
                .reference("AO-PROCHE")
                .objet("Route R1")
                .dateLimite(LocalDateTime.now().plusDays(2))
                .build();
        AppelOffre aoLointain = AppelOffre.builder()
                .id(2L)
                .reference("AO-LOIN")
                .objet("Pont P1")
                .dateLimite(LocalDateTime.now().plusDays(20))
                .build();

        DocumentEntreprise docExpire = DocumentEntreprise.builder()
                .id(100L)
                .entreprise(entreprise)
                .typeDocument("Attestation CNSS")
                .dateExpiration(LocalDate.now().minusDays(2))
                .statut(StatutDocument.VALIDE)
                .build();
        DocumentEntreprise docBientot = DocumentEntreprise.builder()
                .id(101L)
                .entreprise(entreprise)
                .typeDocument("Attestation fiscale")
                .dateExpiration(LocalDate.now().plusDays(10))
                .statut(StatutDocument.VALIDE)
                .build();
        DocumentEntreprise docValideLoin = DocumentEntreprise.builder()
                .id(102L)
                .entreprise(entreprise)
                .typeDocument("Assurance RC")
                .dateExpiration(LocalDate.now().plusDays(60))
                .statut(StatutDocument.VALIDE)
                .build();

        when(entrepriseRepository.findAll()).thenReturn(List.of(entreprise));
        when(appelOffreRepository.findAll()).thenReturn(List.of(aoProche, aoLointain));
        when(documentEntrepriseRepository.findAll()).thenReturn(List.of(docExpire, docBientot, docValideLoin));
        when(notificationRepository.existsByEntrepriseIdAndTypeAndMessage(eq(10L), any(), any()))
                .thenReturn(false);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        int created = notificationService.verifierAlertes();

        assertThat(created).isEqualTo(3);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(3)).save(captor.capture());

        List<Notification> saved = captor.getAllValues();
        assertThat(saved.get(0).getType()).isEqualTo(TypeNotification.ECHEANCE_AO);
        assertThat(saved.get(0).isCritique()).isTrue();
        assertThat(saved.get(1).getType()).isEqualTo(TypeNotification.EXPIRATION_DOCUMENT);
        assertThat(saved.get(1).isCritique()).isTrue();
        assertThat(saved.get(2).getType()).isEqualTo(TypeNotification.EXPIRATION_DOCUMENT);
        assertThat(saved.get(2).isCritique()).isFalse();
    }

    @Test
    void verifierAlertes_whenDuplicatesExist_shouldSkipCreatingNotifications() {
        Entreprise entreprise = Entreprise.builder().id(10L).raisonSociale("Atlas BTP").build();
        AppelOffre aoProche = AppelOffre.builder()
                .id(1L)
                .reference("AO-DUP")
                .objet("École")
                .dateLimite(LocalDateTime.now().plusDays(5))
                .build();

        when(entrepriseRepository.findAll()).thenReturn(List.of(entreprise));
        when(appelOffreRepository.findAll()).thenReturn(List.of(aoProche));
        when(documentEntrepriseRepository.findAll()).thenReturn(List.of());
        when(notificationRepository.existsByEntrepriseIdAndTypeAndMessage(eq(10L), any(), any()))
                .thenReturn(true);

        int created = notificationService.verifierAlertes();

        assertThat(created).isZero();
        verify(notificationRepository, never()).save(any());
    }
}
