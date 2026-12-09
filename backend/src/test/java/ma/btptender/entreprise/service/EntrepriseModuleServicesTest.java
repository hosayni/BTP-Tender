package ma.btptender.entreprise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import ma.btptender.entreprise.dto.DocumentEntrepriseRequest;
import ma.btptender.entreprise.dto.DocumentEntrepriseResponse;
import ma.btptender.entreprise.dto.EntrepriseRequest;
import ma.btptender.entreprise.dto.EntrepriseResponse;
import ma.btptender.entreprise.dto.RenouvelerDocumentRequest;
import ma.btptender.entreprise.dto.UtilisateurRequest;
import ma.btptender.entreprise.dto.UtilisateurResponse;
import ma.btptender.entreprise.entity.DocumentEntreprise;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.RoleUtilisateur;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.entity.Utilisateur;
import ma.btptender.entreprise.exception.DocumentEntrepriseNotFoundException;
import ma.btptender.entreprise.exception.DuplicateResourceException;
import ma.btptender.entreprise.exception.PrivilegeEscalationException;
import ma.btptender.entreprise.repository.DocumentEntrepriseRepository;
import ma.btptender.entreprise.repository.EntrepriseRepository;
import ma.btptender.entreprise.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EntrepriseModuleServicesTest {

    @Mock
    private EntrepriseRepository entrepriseRepository;

    @Mock
    private DocumentEntrepriseRepository documentEntrepriseRepository;

    @Mock
    private UtilisateurRepository utilisateurRepository;

    @Mock
    private DatabaseTenantUserLookup tenantUserLookup;

    @InjectMocks
    private EntrepriseService entrepriseService;

    @InjectMocks
    private DocumentEntrepriseService documentEntrepriseService;

    @InjectMocks
    private UtilisateurService utilisateurService;

    @Test
    void databaseTenantUserLookupShouldResolveEntrepriseIdFromKeycloakSub() {
        DatabaseTenantUserLookup realLookup = new DatabaseTenantUserLookup(utilisateurRepository);
        Entreprise entreprise = Entreprise.builder().id(12L).build();
        Utilisateur user = Utilisateur.builder().keycloakId("sub-12").entreprise(entreprise).build();

        when(utilisateurRepository.findByKeycloakId("sub-12")).thenReturn(Optional.of(user));
        when(utilisateurRepository.findByKeycloakId("unknown")).thenReturn(Optional.empty());

        assertThat(realLookup.findEntrepriseIdByKeycloakId("sub-12")).contains(12L);
        assertThat(realLookup.findEntrepriseIdByKeycloakId("unknown")).isEmpty();
        assertThat(realLookup.findEntrepriseIdByKeycloakId("  ")).isEmpty();
    }

    @Test
    void entrepriseServiceShouldCreateAndFilterByTenant() {
        Entreprise ent1 = Entreprise.builder()
                .id(1L)
                .raisonSociale("Atlas BTP")
                .secteurActivite("Bâtiment")
                .localisation("Casablanca")
                .qualifications(List.of("Classe 1"))
                .capaciteFinanciere(new BigDecimal("5000000"))
                .build();

        when(entrepriseRepository.save(any(Entreprise.class))).thenReturn(ent1);
        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(ent1));
        when(tenantUserLookup.findEntrepriseIdByKeycloakId("sub-u1")).thenReturn(Optional.of(1L));

        EntrepriseResponse created = entrepriseService.create(new EntrepriseRequest(
                "Atlas BTP", "Bâtiment", "Casablanca", List.of("Classe 1", "Classe 1"), new BigDecimal("5000000")));
        assertThat(created.id()).isEqualTo(1L);

        List<EntrepriseResponse> scoped = entrepriseService.listAccessible("sub-u1", false);
        assertThat(scoped).hasSize(1);
        assertThat(scoped.get(0).raisonSociale()).isEqualTo("Atlas BTP");
    }

    @Test
    void documentServiceShouldRejectCrossEnterpriseAccessAndSupportRenewal() {
        Entreprise ent1 = Entreprise.builder().id(1L).raisonSociale("Ent 1").build();
        DocumentEntreprise doc = DocumentEntreprise.builder()
                .id(10L)
                .entreprise(ent1)
                .typeDocument("CNSS")
                .fichierUrl("https://docs.local/old.pdf")
                .dateExpiration(LocalDate.now().minusDays(5))
                .statut(StatutDocument.VALIDE)
                .build();

        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(ent1));
        when(documentEntrepriseRepository.save(any(DocumentEntreprise.class))).thenReturn(doc);
        when(documentEntrepriseRepository.findByIdAndEntrepriseId(10L, 1L)).thenReturn(Optional.of(doc));
        when(documentEntrepriseRepository.findByIdAndEntrepriseId(10L, 2L)).thenReturn(Optional.empty());

        DocumentEntrepriseResponse added = documentEntrepriseService.addDocument(
                1L, new DocumentEntrepriseRequest("CNSS", "https://docs.local/old.pdf", LocalDate.now().minusDays(5), null));
        assertThat(added.expire()).isTrue();
        assertThat(added.statut()).isEqualTo(StatutDocument.VALIDE);

        LocalDate nextYear = LocalDate.now().plusYears(1);
        DocumentEntrepriseResponse renewed = documentEntrepriseService.renouveler(
                1L, 10L, new RenouvelerDocumentRequest("https://docs.local/new.pdf", nextYear));
        assertThat(renewed.expire()).isFalse();
        assertThat(renewed.fichierUrl()).isEqualTo("https://docs.local/new.pdf");

        assertThatThrownBy(() -> documentEntrepriseService.renouveler(
                2L, 10L, new RenouvelerDocumentRequest("https://docs.local/new.pdf", nextYear)))
                .isInstanceOf(DocumentEntrepriseNotFoundException.class);
    }

    @Test
    void utilisateurServiceShouldPreventPrivilegeEscalationAndDuplicates() {
        Entreprise ent1 = Entreprise.builder().id(1L).build();
        Utilisateur existing = Utilisateur.builder()
                .id(7L)
                .keycloakId("kc-7")
                .nom("Sara")
                .email("sara@atlas.ma")
                .role(RoleUtilisateur.RESP_TECHNIQUE)
                .entreprise(ent1)
                .build();

        assertThatThrownBy(() -> utilisateurService.createForEntreprise(
                1L, new UtilisateurRequest("kc-new", "Admin", "admin@atlas.ma", RoleUtilisateur.ADMIN_PLATEFORME)))
                .isInstanceOf(PrivilegeEscalationException.class);

        when(entrepriseRepository.findById(1L)).thenReturn(Optional.of(ent1));
        when(utilisateurRepository.existsByKeycloakId("kc-dup")).thenReturn(true);

        assertThatThrownBy(() -> utilisateurService.createForEntreprise(
                1L, new UtilisateurRequest("kc-dup", "Ali", "ali@atlas.ma", RoleUtilisateur.RESP_MARCHES)))
                .isInstanceOf(DuplicateResourceException.class);

        when(utilisateurRepository.findByIdAndEntrepriseId(7L, 1L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> utilisateurService.updateForEntreprise(
                1L, 7L,
                new UtilisateurRequest("kc-7", "Sara", "sara@atlas.ma", RoleUtilisateur.ADMIN_ENTREPRISE),
                "kc-7", false))
                .isInstanceOf(PrivilegeEscalationException.class);

        when(utilisateurRepository.save(any(Utilisateur.class))).thenReturn(existing);
        UtilisateurResponse updatedByAdmin = utilisateurService.updateForEntreprise(
                1L, 7L,
                new UtilisateurRequest("kc-7", "Sara", "sara@atlas.ma", RoleUtilisateur.RESP_MARCHES),
                "kc-admin-ent", false);
        assertThat(updatedByAdmin.role()).isEqualTo(RoleUtilisateur.RESP_MARCHES);
        verify(utilisateurRepository).save(existing);
    }
}
