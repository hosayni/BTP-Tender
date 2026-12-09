package ma.btptender.matching.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import ma.btptender.appeloffre.entity.AppelOffre;
import ma.btptender.appeloffre.exception.AppelOffreNotFoundException;
import ma.btptender.appeloffre.repository.AppelOffreRepository;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.exception.EntrepriseNotFoundException;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import ma.btptender.matching.dto.ExigencesAORequest;
import ma.btptender.matching.dto.ResultatMatchingResponse;
import ma.btptender.matching.dto.StatutCritere;
import ma.btptender.matching.entity.CritereEvaluation;
import ma.btptender.matching.entity.ResultatMatching;
import ma.btptender.matching.entity.SourceExigences;
import ma.btptender.matching.repository.ResultatMatchingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MatchingServiceTest {

    @Mock
    private EntrepriseRepository entrepriseRepository;

    @Mock
    private AppelOffreRepository appelOffreRepository;

    @Mock
    private ResultatMatchingRepository resultatMatchingRepository;

    @InjectMocks
    private MatchingService matchingService;

    private Entreprise entreprise;
    private AppelOffre appelOffre;

    @BeforeEach
    void setUp() {
        entreprise = Entreprise.builder()
                .id(1L)
                .raisonSociale("Atlas BTP")
                .secteurActivite("Bâtiment")
                .localisation("Casablanca")
                .qualifications(List.of("Classe 1", "VRD"))
                .capaciteFinanciere(new BigDecimal("6000000"))
                .documents(List.of(
                        DocumentEntreprise.builder()
                                .id(10L)
                                .typeDocument("CNSS")
                                .fichierUrl("https://docs.local/cnss.pdf")
                                .dateExpiration(LocalDate.now().plusMonths(6))
                                .statut(StatutDocument.VALIDE)
                                .build(),
                        DocumentEntreprise.builder()
                                .id(11L)
                                .typeDocument("Attestation Fiscale")
                                .fichierUrl("https://docs.local/fisc.pdf")
                                .dateExpiration(LocalDate.now().minusDays(2))
                                .statut(StatutDocument.VALIDE)
                                .build()))
                .build();

        appelOffre = AppelOffre.builder()
                .id(10L)
                .reference("AO-2026-001")
                .objet("Construction lycée")
                .organisme("AREF")
                .secteur("batiment")
                .localisation("CASABLANCA")
                .dateLimite(LocalDateTime.now().plusDays(15))
                .build();
    }

    @Test
    void analyserShouldCompute100PercentWhenAllCriteriaMatch() {
        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(entreprise));
        when(appelOffreRepository.findById(10L)).thenReturn(Optional.of(appelOffre));
        when(resultatMatchingRepository.save(any(ResultatMatching.class)))
                .thenAnswer(inv -> {
                    ResultatMatching r = inv.getArgument(0);
                    r.setId(50L);
                    return r;
                });

        ExigencesAORequest req = new ExigencesAORequest(
                List.of("Classe 1", "vrd"),
                new BigDecimal("5000000"),
                null,
                List.of("cnss"));

        ResultatMatchingResponse response = matchingService.analyser(1L, 10L, req);

        assertThat(response.scoreCompatibilite()).isEqualTo(100.0);
        assertThat(response.tauxCouverture()).isEqualTo(100.0);
        assertThat(response.scoreProvisoire()).isFalse();
        assertThat(response.sourceExigences()).isEqualTo(SourceExigences.SAISIE_MANUELLE);
        assertThat(response.criteresManquants()).isEmpty();
        assertThat(response.criteresIndisponibles()).isEmpty();
        assertThat(response.avertissements()).isEmpty();
    }

    @Test
    void analyserWithoutExigencesShouldGiveZeroForUnavailableCriteriaAndMarkProvisional() {
        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(entreprise));
        when(appelOffreRepository.findById(10L)).thenReturn(Optional.of(appelOffre));
        when(resultatMatchingRepository.save(any(ResultatMatching.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ResultatMatchingResponse response = matchingService.analyser(1L, 10L, null);

        assertThat(response.scoreCompatibilite()).isEqualTo(40.0);
        assertThat(response.tauxCouverture()).isEqualTo(40.0);
        assertThat(response.scoreProvisoire()).isTrue();
        assertThat(response.sourceExigences()).isEqualTo(SourceExigences.AUCUNE);
        assertThat(response.criteresSatisfaits()).hasSize(2);
        assertThat(response.criteresIndisponibles()).hasSize(3);
        assertThat(response.criteresManquants()).isEmpty();
    }

    @Test
    void analyserShouldNeverCompareCautionProvisoireToCapaciteFinanciere() {
        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(entreprise));
        when(appelOffreRepository.findById(10L)).thenReturn(Optional.of(appelOffre));
        when(resultatMatchingRepository.save(any(ResultatMatching.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ExigencesAORequest req = new ExigencesAORequest(
                null,
                null,
                new BigDecimal("100000"),
                null);

        ResultatMatchingResponse response = matchingService.analyser(1L, 10L, req);

        assertThat(response.scoreCompatibilite()).isEqualTo(40.0);
        assertThat(response.tauxCouverture()).isEqualTo(40.0);
        assertThat(response.scoreProvisoire()).isTrue();
        assertThat(response.criteresIndisponibles())
                .anyMatch(s -> s.contains("Caution provisoire"))
                .anyMatch(s -> s.contains("Capacité financière"));
    }

    @Test
    void analyserShouldComputeProportionalQualificationsAndRejectExpiredDocumentEvenIfStatutValide() {
        appelOffre.setDateLimite(LocalDateTime.now().minusDays(1));
        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(entreprise));
        when(appelOffreRepository.findById(10L)).thenReturn(Optional.of(appelOffre));
        when(resultatMatchingRepository.save(any(ResultatMatching.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ExigencesAORequest req = new ExigencesAORequest(
                List.of("Classe 1", "Hydraulique"),
                new BigDecimal("5000000"),
                null,
                List.of("CNSS", "Attestation Fiscale"));

        ResultatMatchingResponse response = matchingService.analyser(1L, 10L, req);

        // Secteur (25) + Localisation (15) + Quals (12.5) + Finance (20) + Docs (7.5) = 80.0
        assertThat(response.scoreCompatibilite()).isEqualTo(80.0);
        assertThat(response.tauxCouverture()).isEqualTo(100.0);
        assertThat(response.scoreProvisoire()).isFalse();
        assertThat(response.criteresManquants())
                .anyMatch(s -> s.contains("Hydraulique"))
                .anyMatch(s -> s.contains("Attestation Fiscale (expiré)"));
        assertThat(response.avertissements())
                .anyMatch(s -> s.contains("date limite"));
    }

    @Test
    void analyserShouldThrowWhenEntrepriseOrAppelOffreNotFound() {
        when(entrepriseRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> matchingService.analyser(99L, 10L, null))
                .isInstanceOf(EntrepriseNotFoundException.class);

        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(entreprise));
        when(appelOffreRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> matchingService.analyser(1L, 99L, null))
                .isInstanceOf(AppelOffreNotFoundException.class);
    }

    @Test
    void analyserShouldPersistDetailsAndHistoryShouldReturnThemWithoutRecalculation() {
        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(entreprise));
        when(appelOffreRepository.findById(10L)).thenReturn(Optional.of(appelOffre));
        when(resultatMatchingRepository.save(any(ResultatMatching.class)))
                .thenAnswer(inv -> {
                    ResultatMatching r = inv.getArgument(0);
                    r.setId(77L);
                    return r;
                });

        matchingService.analyser(1L, 10L, null);

        ArgumentCaptor<ResultatMatching> captor = ArgumentCaptor.forClass(ResultatMatching.class);
        org.mockito.Mockito.verify(resultatMatchingRepository).save(captor.capture());
        ResultatMatching persisted = captor.getValue();
        assertThat(persisted.getDetailsEvaluation()).hasSize(5);

        when(entrepriseRepository.existsById(1L)).thenReturn(true);
        when(resultatMatchingRepository.findByEntrepriseIdOrderByDateAnalyseDesc(1L))
                .thenReturn(List.of(persisted));
        when(resultatMatchingRepository.findByIdAndEntrepriseId(77L, 1L))
                .thenReturn(Optional.of(persisted));

        List<ResultatMatchingResponse> history = matchingService.listByEntreprise(1L);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).detailsEvaluation()).hasSize(5);
        assertThat(history.get(0).detailsEvaluation().get(0).nomCritere()).isEqualTo("Secteur");
        assertThat(history.get(0).detailsEvaluation().get(0).statut()).isEqualTo(StatutCritere.SATISFAIT);

        ResultatMatchingResponse detail = matchingService.getByIdAndEntreprise(77L, 1L);
        assertThat(detail.detailsEvaluation()).hasSize(5);
        assertThat(detail.detailsEvaluation().get(2).statut()).isEqualTo(StatutCritere.INDISPONIBLE);
    }
}
