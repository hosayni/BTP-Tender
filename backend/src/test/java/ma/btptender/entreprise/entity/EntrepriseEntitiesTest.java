package ma.btptender.entreprise.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class EntrepriseEntitiesTest {

    @Test
    void estExpireShouldDistinguishAdministrativeStatusAndRealExpirationDate() {
        LocalDate today = LocalDate.of(2026, 12, 9);

        DocumentEntreprise expiredByDate = DocumentEntreprise.builder()
                .typeDocument("CNSS")
                .fichierUrl("https://docs.local/cnss.pdf")
                .dateExpiration(today.minusDays(1))
                .statut(StatutDocument.VALIDE)
                .build();

        DocumentEntreprise validOnBoundary = DocumentEntreprise.builder()
                .typeDocument("RC")
                .fichierUrl("https://docs.local/rc.pdf")
                .dateExpiration(today)
                .statut(StatutDocument.VALIDE)
                .build();

        assertThat(expiredByDate.estExpire(today)).isTrue();
        assertThat(validOnBoundary.estExpire(today)).isFalse();
    }

    @Test
    void renouvelerShouldUpdateUrlDateAndSetStatusToValide() {
        DocumentEntreprise doc = DocumentEntreprise.builder()
                .typeDocument("ATTESTATION_FISCALE")
                .fichierUrl("https://docs.local/old.pdf")
                .dateExpiration(LocalDate.of(2026, 1, 1))
                .statut(StatutDocument.EXPIRE)
                .build();

        LocalDate nextYear = LocalDate.of(2027, 12, 31);
        doc.renouveler("  https://docs.local/new.pdf  ", nextYear);

        assertThat(doc.getFichierUrl()).isEqualTo("https://docs.local/new.pdf");
        assertThat(doc.getDateExpiration()).isEqualTo(nextYear);
        assertThat(doc.getStatut()).isEqualTo(StatutDocument.VALIDE);

        assertThatThrownBy(() -> doc.renouveler(" ", nextYear))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> doc.renouveler("https://docs.local/new.pdf", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getDocumentsValidesShouldExcludeExpiredAndNonValidDocuments() {
        LocalDate today = LocalDate.of(2026, 12, 9);
        Entreprise entreprise = Entreprise.builder()
                .id(1L)
                .raisonSociale("Atlas BTP")
                .secteurActivite("Bâtiment")
                .localisation("Casablanca")
                .build();

        DocumentEntreprise valid = DocumentEntreprise.builder()
                .typeDocument("CNSS")
                .fichierUrl("https://docs.local/cnss.pdf")
                .dateExpiration(today.plusDays(30))
                .statut(StatutDocument.VALIDE)
                .build();

        DocumentEntreprise validStatusButExpiredDate = DocumentEntreprise.builder()
                .typeDocument("FISC")
                .fichierUrl("https://docs.local/fisc.pdf")
                .dateExpiration(today.minusDays(2))
                .statut(StatutDocument.VALIDE)
                .build();

        DocumentEntreprise toRenew = DocumentEntreprise.builder()
                .typeDocument("ASSURANCE")
                .fichierUrl("https://docs.local/assur.pdf")
                .dateExpiration(today.plusDays(10))
                .statut(StatutDocument.A_RENOUVELER)
                .build();

        entreprise.addDocument(valid);
        entreprise.addDocument(validStatusButExpiredDate);
        entreprise.addDocument(toRenew);

        List<DocumentEntreprise> valides = entreprise.getDocumentsValides(today);
        assertThat(valides).containsExactly(valid);
    }

    @Test
    void utilisateurHelpersShouldReflectRoleAndEntrepriseMembership() {
        Entreprise ent = Entreprise.builder().id(5L).build();
        Utilisateur admin = Utilisateur.builder()
                .keycloakId("kc-admin")
                .role(RoleUtilisateur.ADMIN_PLATEFORME)
                .build();
        Utilisateur member = Utilisateur.builder()
                .keycloakId("kc-user")
                .role(RoleUtilisateur.RESP_MARCHES)
                .entreprise(ent)
                .build();

        assertThat(admin.estAdminPlateforme()).isTrue();
        assertThat(admin.appartientAEntreprise(5L)).isFalse();
        assertThat(member.estAdminPlateforme()).isFalse();
        assertThat(member.appartientAEntreprise(5L)).isTrue();
        assertThat(member.appartientAEntreprise(9L)).isFalse();
    }
}
