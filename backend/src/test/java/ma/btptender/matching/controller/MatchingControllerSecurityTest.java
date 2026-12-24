package ma.btptender.matching.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import ma.btptender.config.KeycloakJwtAuthenticationConverter;
import ma.btptender.config.SecurityConfig;
import ma.btptender.config.TenantSecurityService;
import ma.btptender.entreprise.entity.Entreprise;
import ma.btptender.entreprise.entity.Utilisateur;
import ma.btptender.entreprise.repository.UtilisateurRepository;
import ma.btptender.entreprise.service.DatabaseTenantUserLookup;
import ma.btptender.matching.dto.CritereEvaluationDto;
import ma.btptender.matching.dto.ResultatMatchingResponse;
import ma.btptender.matching.dto.StatutCritere;
import ma.btptender.matching.entity.SourceExigences;
import ma.btptender.matching.exception.MatchingExceptionHandler;
import ma.btptender.matching.service.MatchingService;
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

@WebMvcTest(controllers = MatchingController.class)
@Import({
    SecurityConfig.class,
    KeycloakJwtAuthenticationConverter.class,
    TenantSecurityService.class,
    DatabaseTenantUserLookup.class,
    MatchingExceptionHandler.class
})
@TestPropertySource(properties = {
    "btp.security.oauth2-enabled=true",
    "btp.security.keycloak-client-id=btp-tender-backend"
})
class MatchingControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UtilisateurRepository utilisateurRepository;

    @MockitoBean
    private MatchingService matchingService;

    @Test
    void shouldReturn401WhenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/matching/1/10"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/matching/entreprises/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allFiveRolesShouldAccessOwnEntrepriseAndBeBlockedFromOtherEntreprise() throws Exception {
        List<CritereEvaluationDto> sampleDetails = List.of(
                new CritereEvaluationDto("Secteur", StatutCritere.SATISFAIT, 25.0, 25.0, "Secteur compatible"),
                new CritereEvaluationDto("Qualifications", StatutCritere.INDISPONIBLE, 25.0, 0.0, "Indisponible"));
        ResultatMatchingResponse sample = new ResultatMatchingResponse(
                100L, 1L, 10L, "AO-1", 40.0, 40.0, true, SourceExigences.AUCUNE,
                List.of("Secteur"), List.of(), List.of("Qualifications"), List.of(), sampleDetails, LocalDateTime.now());
        when(matchingService.analyser(eq(1L), eq(10L), any())).thenReturn(sample);
        when(matchingService.listByEntreprise(1L)).thenReturn(List.of(sample));
        when(matchingService.getByIdAndEntreprise(100L, 1L)).thenReturn(sample);

        for (String role : List.of("ADMIN_ENTREPRISE", "RESP_MARCHES", "RESP_TECHNIQUE", "RESP_ADMIN_FINANCIER")) {
            String token = "tok-" + role;
            String sub = "kc-" + role;
            mockJwt(token, sub, role);
            linkUser(sub, 1L);

            mockMvc.perform(post("/api/matching/1/10").header("Authorization", "Bearer " + token))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.detailsEvaluation.length()").value(2));
            mockMvc.perform(get("/api/matching/entreprises/1").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].detailsEvaluation.length()").value(2))
                    .andExpect(jsonPath("$[0].detailsEvaluation[0].nomCritere").value("Secteur"));
            mockMvc.perform(get("/api/matching/entreprises/1/100").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.detailsEvaluation[1].statut").value("INDISPONIBLE"));

            mockMvc.perform(post("/api/matching/2/10").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/matching/entreprises/2").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        mockJwt("tok-plat", "kc-plat", "ADMIN_PLATEFORME");
        when(matchingService.analyser(eq(2L), eq(10L), any())).thenReturn(sample);
        mockMvc.perform(post("/api/matching/2/10").header("Authorization", "Bearer tok-plat"))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldRejectInvalidExigencesPayloadWith400() throws Exception {
        mockJwt("tok-marches", "kc-marches", "RESP_MARCHES");
        linkUser("kc-marches", 1L);

        mockMvc.perform(post("/api/matching/1/10")
                        .header("Authorization", "Bearer tok-marches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "capaciteFinanciereMin": -100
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
