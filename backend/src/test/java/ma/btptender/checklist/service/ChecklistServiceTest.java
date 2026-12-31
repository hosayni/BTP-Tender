package ma.btptender.checklist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ma.btptender.appeloffre.exception.AppelOffreNotFoundException;
import ma.btptender.appeloffre.repository.AppelOffreRepository;
import ma.btptender.checklist.dto.ChecklistDossierResponse;
import ma.btptender.checklist.entity.ChecklistDossier;
import ma.btptender.checklist.entity.ChecklistItem;
import ma.btptender.checklist.entity.StatutDossier;
import ma.btptender.checklist.entity.StatutItemChecklist;
import ma.btptender.checklist.exception.ChecklistItemNotFoundException;
import ma.btptender.checklist.exception.ChecklistNotFoundException;
import ma.btptender.checklist.repository.ChecklistDossierRepository;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.exception.EntrepriseNotFoundException;
import ma.btptender.entreprise.repository.DocumentEntrepriseRepository;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ChecklistServiceTest {

    @Mock
    private ChecklistDossierRepository checklistDossierRepository;

    @Mock
    private DocumentEntrepriseRepository documentEntrepriseRepository;

    @Mock
    private EntrepriseRepository entrepriseRepository;

    @Mock
    private AppelOffreRepository appelOffreRepository;

    @InjectMocks
    private ChecklistService checklistService;

    @Test
    void genererChecklist_shouldClassifyDisponibleExpireeAndManquante() {
        DocumentEntreprise cnssValide = DocumentEntreprise.builder()
                .id(10L)
                .typeDocument("Attestation CNSS")
                .fichierUrl("https://files.example/cnss.pdf")
                .dateExpiration(LocalDate.now().plusMonths(3))
                .statut(StatutDocument.VALIDE)
                .build();

        DocumentEntreprise fiscaleExpiree = DocumentEntreprise.builder()
                .id(11L)
                .typeDocument("Attestation fiscale")
                .fichierUrl("https://files.example/fiscale.pdf")
                .dateExpiration(LocalDate.now().minusDays(5))
                .statut(StatutDocument.VALIDE)
                .build();

        when(entrepriseRepository.existsById(1L)).thenReturn(true);
        when(appelOffreRepository.existsById(2L)).thenReturn(true);
        when(documentEntrepriseRepository.findByEntrepriseId(1L))
                .thenReturn(List.of(cnssValide, fiscaleExpiree));
        when(checklistDossierRepository.save(any(ChecklistDossier.class))).thenAnswer(invocation -> {
            ChecklistDossier dossier = invocation.getArgument(0);
            dossier.setId(50L);
            return dossier;
        });

        ChecklistDossierResponse response = checklistService.genererChecklist(
                1L, 2L, List.of("Attestation CNSS", "Attestation fiscale", "Caution provisoire"));

        assertThat(response.id()).isEqualTo(50L);
        assertThat(response.entrepriseId()).isEqualTo(1L);
        assertThat(response.appelOffreId()).isEqualTo(2L);
        assertThat(response.tauxAvancement()).isEqualTo(0);
        assertThat(response.statutDossier()).isEqualTo(StatutDossier.EN_COURS);
        assertThat(response.items()).hasSize(3);

        assertThat(response.items().get(0).statut()).isEqualTo(StatutItemChecklist.DISPONIBLE);
        assertThat(response.items().get(0).documentEntrepriseId()).isEqualTo(10L);

        assertThat(response.items().get(1).statut()).isEqualTo(StatutItemChecklist.EXPIREE);
        assertThat(response.items().get(1).documentEntrepriseId()).isEqualTo(11L);

        assertThat(response.items().get(2).statut()).isEqualTo(StatutItemChecklist.MANQUANTE);
        assertThat(response.items().get(2).documentEntrepriseId()).isNull();
    }

    @Test
    void marquerPiecePrete_shouldUpdateItemAndRecalculateProgressToPret() {
        ChecklistItem item1 = ChecklistItem.builder()
                .id(101L)
                .nomPiece("Attestation CNSS")
                .statut(StatutItemChecklist.PRETE)
                .build();
        ChecklistItem item2 = ChecklistItem.builder()
                .id(102L)
                .nomPiece("Attestation fiscale")
                .statut(StatutItemChecklist.DISPONIBLE)
                .build();

        ChecklistDossier dossier = ChecklistDossier.builder()
                .id(20L)
                .entrepriseId(1L)
                .appelOffreId(2L)
                .dateCreation(LocalDateTime.now())
                .tauxAvancement(50)
                .statutDossier(StatutDossier.EN_COURS)
                .items(new ArrayList<>(List.of(item1, item2)))
                .build();

        when(checklistDossierRepository.findById(20L)).thenReturn(Optional.of(dossier));
        when(checklistDossierRepository.save(any(ChecklistDossier.class))).thenAnswer(inv -> inv.getArgument(0));

        ChecklistDossierResponse updated = checklistService.marquerPiecePrete(20L, 102L);

        assertThat(updated.tauxAvancement()).isEqualTo(100);
        assertThat(updated.statutDossier()).isEqualTo(StatutDossier.PRET);
        assertThat(updated.items().get(1).statut()).isEqualTo(StatutItemChecklist.PRETE);
        verify(checklistDossierRepository).save(dossier);
    }

    @Test
    void genererChecklist_whenEntrepriseMissing_shouldThrow() {
        when(entrepriseRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> checklistService.genererChecklist(99L, 2L, List.of("CNSS")))
                .isInstanceOf(EntrepriseNotFoundException.class);
    }

    @Test
    void genererChecklist_whenAppelOffreMissing_shouldThrow() {
        when(entrepriseRepository.existsById(1L)).thenReturn(true);
        when(appelOffreRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> checklistService.genererChecklist(1L, 99L, List.of("CNSS")))
                .isInstanceOf(AppelOffreNotFoundException.class);
    }

    @Test
    void marquerPiecePrete_whenChecklistOrItemMissing_shouldThrow() {
        when(checklistDossierRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> checklistService.marquerPiecePrete(404L, 1L))
                .isInstanceOf(ChecklistNotFoundException.class);

        ChecklistDossier dossier = ChecklistDossier.builder()
                .id(20L)
                .entrepriseId(1L)
                .appelOffreId(2L)
                .dateCreation(LocalDateTime.now())
                .tauxAvancement(0)
                .statutDossier(StatutDossier.INCOMPLET)
                .items(new ArrayList<>())
                .build();
        when(checklistDossierRepository.findById(20L)).thenReturn(Optional.of(dossier));

        assertThatThrownBy(() -> checklistService.marquerPiecePrete(20L, 999L))
                .isInstanceOf(ChecklistItemNotFoundException.class);
    }
}
