package ma.btptender.entreprise.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ma.btptender.config.KeycloakJwtAuthenticationConverter;
import ma.btptender.config.SecurityConfig;
import ma.btptender.config.TenantSecurityService;
import ma.btptender.entreprise.dto.DocumentEntrepriseResponse;
import ma.btptender.entreprise.dto.EntrepriseResponse;
import ma.btptender.entreprise.dto.UtilisateurResponse;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.RoleUtilisateur;
import ma.btptender.entreprise.entity.StatutDocument;
import ma.btptender.entreprise.entity.Utilisateur;
import ma.btptender.entreprise.exception.DocumentEntrepriseNotFoundException;
import ma.btptender.entreprise.exception.EntrepriseExceptionHandler;
import ma.btptender.entreprise.exception.PrivilegeEscalationException;
import ma.btptender.entreprise.repository.UtilisateurRepository;
import ma.btptender.entreprise.service.DatabaseTenantUserLookup;
import ma.btptender.entreprise.service.DocumentEntrepriseService;
import ma.btptender.entreprise.service.EntrepriseService;
import ma.btptender.entreprise.service.UtilisateurService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
    EntrepriseController.class,
    DocumentEntrepriseController.class,
    UtilisateurController.class
})
@Import({
    SecurityConfig.class,
    KeycloakJwtAuthenticationConverter.class,
    TenantSecurityService.class,
    DatabaseTenantUserLookup.class,
    EntrepriseExceptionHandler.class
})
@TestPropertySource(properties = {
    "btp.security.oauth2-enabled=true",
    "btp.security.keycloak-client-id=btp-tender-backend"
})
class EntrepriseControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UtilisateurRepository utilisateurRepository;

    @MockitoBean
    private EntrepriseService entrepriseService;

    @MockitoBean
    private DocumentEntrepriseService documentEntrepriseService;

    @MockitoBean
    private UtilisateurService utilisateurService;

    @Test
    void onlyAdminPlateformeCanCreateEntreprise() throws Exception {
        mockJwt("tok-plat", "kc-plat", "ADMIN_PLATEFORME");
        mockJwt("tok-ent", "kc-ent", "ADMIN_ENTREPRISE");
        linkUser("kc-ent", 1L);

        when(entrepriseService.create(any())).thenReturn(new EntrepriseResponse(
                1L, "Atlas BTP", "Bâtiment", "Rabat", List.of("Classe 1"), new BigDecimal("1000000"), 0));

        String payload = """
                {
                  "raisonSociale": "Atlas BTP",
                  "secteurActivite": "Bâtiment",
                  "localisation": "Rabat",
                  "qualifications": ["Classe 1"],
                  "capaciteFinanciere": 1000000
                }
                """;

        mockMvc.perform(post("/api/entreprises")
                        .header("Authorization", "Bearer tok-plat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/entreprises")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    void entrepriseReadAndUpdateShouldEnforceRbacAndTenantIsolation() throws Exception {
        mockJwt("tok-marches", "kc-marches", "RESP_MARCHES");
        mockJwt("tok-ent", "kc-ent", "ADMIN_ENTREPRISE");
        linkUser("kc-marches", 1L);
        linkUser("kc-ent", 1L);

        EntrepriseResponse resp = new EntrepriseResponse(
                1L, "Atlas BTP", "Bâtiment", "Rabat", List.of(), BigDecimal.TEN, 1);
        when(entrepriseService.getById(1L)).thenReturn(resp);
        when(entrepriseService.update(eq(1L), any())).thenReturn(resp);

        String updatePayload = """
                {
                  "raisonSociale": "Atlas BTP",
                  "secteurActivite": "Bâtiment",
                  "localisation": "Rabat"
                }
                """;

        mockMvc.perform(get("/api/entreprises/1").header("Authorization", "Bearer tok-marches"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/entreprises/2").header("Authorization", "Bearer tok-marches"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/entreprises/1")
                        .header("Authorization", "Bearer tok-marches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/entreprises/1")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/entreprises/2")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isForbidden());
    }

    @Test
    void documentsShouldEnforceRolePermissionsAndCrossEnterpriseIsolation() throws Exception {
        mockJwt("tok-marches", "kc-marches", "RESP_MARCHES");
        mockJwt("tok-tech", "kc-tech", "RESP_TECHNIQUE");
        mockJwt("tok-fin", "kc-fin", "RESP_ADMIN_FINANCIER");
        linkUser("kc-marches", 1L);
        linkUser("kc-tech", 1L);
        linkUser("kc-fin", 1L);

        DocumentEntrepriseResponse docResp = new DocumentEntrepriseResponse(
                10L, 1L, "CNSS", "https://docs.local/cnss.pdf", LocalDate.now().plusMonths(3), StatutDocument.VALIDE, false);
        when(documentEntrepriseService.listByEntreprise(1L, false)).thenReturn(List.of(docResp));
        when(documentEntrepriseService.addDocument(eq(1L), any())).thenReturn(docResp);
        when(documentEntrepriseService.renouveler(eq(1L), eq(99L), any()))
                .thenThrow(new DocumentEntrepriseNotFoundException(99L, 1L));

        String docPayload = """
                {
                  "typeDocument": "CNSS",
                  "fichierUrl": "https://docs.local/cnss.pdf"
                }
                """;
        String renewPayload = """
                {
                  "nouvelleUrl": "https://docs.local/cnss-v2.pdf",
                  "nouvelleDateExpiration": "2027-12-31"
                }
                """;

        mockMvc.perform(get("/api/entreprises/1/documents").header("Authorization", "Bearer tok-marches"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/entreprises/1/documents")
                        .header("Authorization", "Bearer tok-marches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/entreprises/1/documents")
                        .header("Authorization", "Bearer tok-tech")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docPayload))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/entreprises/2/documents")
                        .header("Authorization", "Bearer tok-tech")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(docPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/entreprises/1/documents/99/renouveler")
                        .header("Authorization", "Bearer tok-fin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(renewPayload))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/entreprises/1/documents/10")
                        .header("Authorization", "Bearer tok-tech"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/entreprises/1/documents/10")
                        .header("Authorization", "Bearer tok-fin"))
                .andExpect(status().isNoContent());
    }

    @Test
    void utilisateursShouldBlockPrivilegeEscalationAndInvalidPayloads() throws Exception {
        mockJwt("tok-ent", "kc-ent", "ADMIN_ENTREPRISE");
        mockJwt("tok-tech", "kc-tech", "RESP_TECHNIQUE");
        linkUser("kc-ent", 1L);
        linkUser("kc-tech", 1L);

        when(utilisateurService.createForEntreprise(eq(1L), any()))
                .thenReturn(new UtilisateurResponse(5L, "kc-new", "Omar", "omar@atlas.ma", RoleUtilisateur.RESP_MARCHES, 1L));

        String validUserPayload = """
                {
                  "keycloakId": "kc-new",
                  "nom": "Omar",
                  "email": "omar@atlas.ma",
                  "role": "RESP_MARCHES"
                }
                """;
        String invalidUserPayload = """
                {
                  "keycloakId": "",
                  "nom": "",
                  "email": "not-an-email",
                  "role": "RESP_MARCHES"
                }
                """;

        mockMvc.perform(post("/api/entreprises/1/utilisateurs")
                        .header("Authorization", "Bearer tok-tech")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUserPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/entreprises/1/utilisateurs")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validUserPayload))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/entreprises/1/utilisateurs")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidUserPayload))
                .andExpect(status().isBadRequest());

        when(utilisateurService.createForEntreprise(eq(1L), any()))
                .thenThrow(new PrivilegeEscalationException("Escalade interdite"));

        mockMvc.perform(post("/api/entreprises/1/utilisateurs")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "keycloakId": "kc-esc",
                                  "nom": "Hacker",
                                  "email": "hack@atlas.ma",
                                  "role": "ADMIN_PLATEFORME"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void listEntreprisesShouldFilterAccordingToRole() throws Exception {
        mockJwt("tok-plat", "kc-plat", "ADMIN_PLATEFORME");
        mockJwt("tok-marches", "kc-marches", "RESP_MARCHES");

        EntrepriseResponse ent1 = new EntrepriseResponse(
                1L, "Atlas BTP", "Bâtiment", "Rabat", List.of(), BigDecimal.TEN, 2);
        EntrepriseResponse ent2 = new EntrepriseResponse(
                2L, "Sahara Travaux", "VRD", "Agadir", List.of(), BigDecimal.ONE, 0);

        when(entrepriseService.listAccessible("kc-plat", true)).thenReturn(List.of(ent1, ent2));
        when(entrepriseService.listAccessible("kc-marches", false)).thenReturn(List.of(ent1));

        mockMvc.perform(get("/api/entreprises"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/entreprises").header("Authorization", "Bearer tok-plat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/entreprises").header("Authorization", "Bearer tok-marches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void updateUtilisateurShouldForbidSelfRoleElevationAndCrossTenantAccess() throws Exception {
        mockJwt("tok-ent", "kc-ent", "ADMIN_ENTREPRISE");
        linkUser("kc-ent", 1L);

        when(utilisateurService.updateForEntreprise(eq(1L), eq(5L), any(), eq("kc-ent"), eq(false)))
                .thenReturn(new UtilisateurResponse(5L, "kc-other", "Ali", "ali@atlas.ma", RoleUtilisateur.RESP_TECHNIQUE, 1L));
        when(utilisateurService.updateForEntreprise(eq(1L), eq(1L), any(), eq("kc-ent"), eq(false)))
                .thenThrow(new PrivilegeEscalationException("Un utilisateur ne peut pas modifier son propre rôle."));

        String updatePayload = """
                {
                  "keycloakId": "kc-other",
                  "nom": "Ali",
                  "email": "ali@atlas.ma",
                  "role": "RESP_TECHNIQUE"
                }
                """;

        mockMvc.perform(put("/api/entreprises/1/utilisateurs/5")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/entreprises/1/utilisateurs/1")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/entreprises/2/utilisateurs/5")
                        .header("Authorization", "Bearer tok-ent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isForbidden());
    }

    @Test
    void createEntrepriseShouldRejectBlankQualificationElement() throws Exception {
        mockJwt("tok-plat", "kc-plat", "ADMIN_PLATEFORME");

        mockMvc.perform(post("/api/entreprises")
                        .header("Authorization", "Bearer tok-plat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "raisonSociale": "Atlas BTP",
                                  "secteurActivite": "Bâtiment",
                                  "localisation": "Rabat",
                                  "qualifications": ["  "]
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    private void mockJwt(String token, String subject, String role) {
        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("realm_access", Map.of("roles", List.of(role)))
                .build();
        when(jwtDecoder.decode(token)).thenReturn(jwt);
    }

    private void linkUser(String keycloakId, Long entrepriseId) {
        Entreprise ent = Entreprise.builder().id(entrepriseId).build();
        Utilisateur user = Utilisateur.builder().keycloakId(keycloakId).entreprise(ent).build();
        when(utilisateurRepository.findByKeycloakId(keycloakId)).thenReturn(Optional.of(user));
    }
}
