package ma.btptender.appeloffre.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import ma.btptender.appeloffre.dto.AppelOffreResponse;
import ma.btptender.appeloffre.dto.CreateAppelOffreRequest;
import ma.btptender.appeloffre.dto.CreateDocumentRequest;
import ma.btptender.appeloffre.dto.DocumentUploadedEvent;
import ma.btptender.appeloffre.entity.AppelOffre;
import ma.btptender.appeloffre.entity.DocumentAO;
import ma.btptender.appeloffre.exception.AppelOffreNotFoundException;
import ma.btptender.appeloffre.exception.DuplicateReferenceException;
import ma.btptender.appeloffre.messaging.AppelOffreEventPublisher;
import ma.btptender.appeloffre.repository.AppelOffreRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class AppelOffreServiceTest {

    @Mock
    private AppelOffreRepository appelOffreRepository;

    @Mock
    private AppelOffreEventPublisher eventPublisher;

    @InjectMocks
    private AppelOffreService appelOffreService;

    @Test
    @SuppressWarnings("unchecked")
    void search_shouldReturnMappedResponsesSortedByDateLimite() {
        AppelOffre ouvert = AppelOffre.builder()
                .id(1L)
                .reference("AO-2026-001")
                .objet("Construction d'un collège à Rabat")
                .organisme("AREF Rabat-Salé-Kénitra")
                .secteur("Bâtiment")
                .localisation("Rabat")
                .dateLimite(LocalDateTime.now().plusDays(15))
                .documents(List.of(DocumentAO.builder()
                        .id(10L)
                        .nomFichier("cps.pdf")
                        .type("CPS")
                        .estScanne(false)
                        .texteExtrait("Extrait CPS")
                        .build()))
                .build();

        AppelOffre cloture = AppelOffre.builder()
                .id(2L)
                .reference("AO-2026-002")
                .objet("Réhabilitation route nationale N1")
                .organisme("Ministère de l'Équipement")
                .secteur("Infrastructure & Routes")
                .localisation("Casablanca")
                .dateLimite(LocalDateTime.now().minusDays(2))
                .documents(List.of())
                .build();

        when(appelOffreRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(ouvert, cloture));

        List<AppelOffreResponse> results = appelOffreService.search("Bâtiment", null, "collège", false);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).reference()).isEqualTo("AO-2026-001");
        assertThat(results.get(0).ouvert()).isTrue();
        assertThat(results.get(0).documents()).hasSize(1);
        assertThat(results.get(0).documents().get(0).nomFichier()).isEqualTo("cps.pdf");
        assertThat(results.get(1).reference()).isEqualTo("AO-2026-002");
        assertThat(results.get(1).ouvert()).isFalse();

        verify(appelOffreRepository).findAll(
                any(Specification.class),
                eq(Sort.by(Sort.Direction.ASC, "dateLimite")));
    }

    @Test
    void getById_whenFound_shouldReturnResponse() {
        AppelOffre ao = AppelOffre.builder()
                .id(5L)
                .reference("AO-2026-005")
                .objet("Alimentation en eau potable")
                .organisme("ONEE")
                .secteur("Hydraulique")
                .localisation("Marrakech")
                .dateLimite(LocalDateTime.now().plusDays(10))
                .documents(List.of())
                .build();

        when(appelOffreRepository.findById(5L)).thenReturn(Optional.of(ao));

        AppelOffreResponse response = appelOffreService.getById(5L);

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.reference()).isEqualTo("AO-2026-005");
        assertThat(response.ouvert()).isTrue();
    }

    @Test
    void getById_whenMissing_shouldThrowNotFound() {
        when(appelOffreRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> appelOffreService.getById(99L))
                .isInstanceOf(AppelOffreNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void importAppelOffre_withDocuments_shouldPersistAndPublishEventPerDocument() {
        LocalDateTime deadline = LocalDateTime.now().plusDays(30);
        CreateAppelOffreRequest request = new CreateAppelOffreRequest(
                "AO-2026-100",
                "Travaux de voirie et assainissement",
                "Commune de Tanger",
                "VRD",
                "Tanger",
                deadline,
                List.of(
                        new CreateDocumentRequest("rc.pdf", "RC", false, "Règlement de consultation"),
                        new CreateDocumentRequest("cps_scan.pdf", "CPS", true, null)));

        when(appelOffreRepository.existsByReference("AO-2026-100")).thenReturn(false);
        when(appelOffreRepository.save(any(AppelOffre.class))).thenAnswer(invocation -> {
            AppelOffre entity = invocation.getArgument(0);
            entity.setId(42L);
            long docId = 100L;
            for (DocumentAO doc : entity.getDocuments()) {
                doc.setId(docId++);
            }
            return entity;
        });

        AppelOffreResponse response = appelOffreService.importAppelOffre(request);

        assertThat(response.id()).isEqualTo(42L);
        assertThat(response.reference()).isEqualTo("AO-2026-100");
        assertThat(response.ouvert()).isTrue();
        assertThat(response.documents()).hasSize(2);

        ArgumentCaptor<DocumentUploadedEvent> eventCaptor = ArgumentCaptor.forClass(DocumentUploadedEvent.class);
        verify(eventPublisher, times(2)).publishDocumentUploaded(eventCaptor.capture());

        List<DocumentUploadedEvent> events = eventCaptor.getAllValues();
        assertThat(events.get(0).appelOffreId()).isEqualTo(42L);
        assertThat(events.get(0).reference()).isEqualTo("AO-2026-100");
        assertThat(events.get(0).documentId()).isEqualTo(100L);
        assertThat(events.get(0).nomFichier()).isEqualTo("rc.pdf");
        assertThat(events.get(0).estScanne()).isFalse();

        assertThat(events.get(1).documentId()).isEqualTo(101L);
        assertThat(events.get(1).nomFichier()).isEqualTo("cps_scan.pdf");
        assertThat(events.get(1).estScanne()).isTrue();
    }

    @Test
    void importAppelOffre_withoutDocuments_shouldStillPublishSingleEvent() {
        CreateAppelOffreRequest request = new CreateAppelOffreRequest(
                "AO-2026-101",
                "Construction d'un pont",
                "ADM",
                "Ouvrages d'art",
                "Fès",
                LocalDateTime.now().plusDays(20),
                List.of());

        when(appelOffreRepository.existsByReference("AO-2026-101")).thenReturn(false);
        when(appelOffreRepository.save(any(AppelOffre.class))).thenAnswer(invocation -> {
            AppelOffre entity = invocation.getArgument(0);
            entity.setId(50L);
            return entity;
        });

        AppelOffreResponse response = appelOffreService.importAppelOffre(request);

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.documents()).isEmpty();

        ArgumentCaptor<DocumentUploadedEvent> eventCaptor = ArgumentCaptor.forClass(DocumentUploadedEvent.class);
        verify(eventPublisher, times(1)).publishDocumentUploaded(eventCaptor.capture());
        assertThat(eventCaptor.getValue().appelOffreId()).isEqualTo(50L);
        assertThat(eventCaptor.getValue().reference()).isEqualTo("AO-2026-101");
        assertThat(eventCaptor.getValue().documentId()).isNull();
    }

    @Test
    void importAppelOffre_whenDuplicateReference_shouldThrowAndNotPublish() {
        CreateAppelOffreRequest request = new CreateAppelOffreRequest(
                "AO-DUP-001",
                "Objet",
                "Organisme",
                "Bâtiment",
                "Agadir",
                LocalDateTime.now().plusDays(5),
                List.of());

        when(appelOffreRepository.existsByReference("AO-DUP-001")).thenReturn(true);

        assertThatThrownBy(() -> appelOffreService.importAppelOffre(request))
                .isInstanceOf(DuplicateReferenceException.class)
                .hasMessageContaining("AO-DUP-001");

        verify(appelOffreRepository, never()).save(any());
        verify(eventPublisher, never()).publishDocumentUploaded(any());
    }

    @Test
    void addDocument_shouldAttachDocumentAndPublishEvent() {
        AppelOffre existing = AppelOffre.builder()
                .id(7L)
                .reference("AO-2026-007")
                .objet("Extension portuaire")
                .organisme("ANP")
                .secteur("Travaux maritimes")
                .localisation("Tanger")
                .dateLimite(LocalDateTime.now().plusDays(25))
                .build();

        when(appelOffreRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(appelOffreRepository.save(any(AppelOffre.class))).thenAnswer(invocation -> {
            AppelOffre entity = invocation.getArgument(0);
            DocumentAO last = entity.getDocuments().get(entity.getDocuments().size() - 1);
            last.setId(300L);
            return entity;
        });

        CreateDocumentRequest docRequest = new CreateDocumentRequest("avis.pdf", "AVIS", true, null);
        AppelOffreResponse response = appelOffreService.addDocument(7L, docRequest);

        assertThat(response.documents()).hasSize(1);
        assertThat(response.documents().get(0).id()).isEqualTo(300L);
        assertThat(response.documents().get(0).nomFichier()).isEqualTo("avis.pdf");

        ArgumentCaptor<DocumentUploadedEvent> eventCaptor = ArgumentCaptor.forClass(DocumentUploadedEvent.class);
        verify(eventPublisher).publishDocumentUploaded(eventCaptor.capture());
        assertThat(eventCaptor.getValue().appelOffreId()).isEqualTo(7L);
        assertThat(eventCaptor.getValue().documentId()).isEqualTo(300L);
        assertThat(eventCaptor.getValue().estScanne()).isTrue();
    }
}
