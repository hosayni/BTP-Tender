package ma.btptender.config;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = SecurityRbacIntegrationTest.TestSecurityController.class)
@Import({
    SecurityConfig.class,
    KeycloakJwtAuthenticationConverter.class,
    TenantSecurityService.class,
    SecurityRbacIntegrationTest.TestSecurityController.class
})
@TestPropertySource(properties = {
    "btp.security.oauth2-enabled=true",
    "btp.security.keycloak-client-id=btp-tender-backend"
})
class SecurityRbacIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private TenantUserLookup tenantUserLookup;

    @RestController
    @RequestMapping("/api/test-security")
    static class TestSecurityController {

        @GetMapping("/admin-plateforme")
        @PreAuthorize("hasRole('ADMIN_PLATEFORME')")
        public String adminPlateformeOnly() {
            return "ok";
        }

        @GetMapping("/admin-entreprise")
        @PreAuthorize("hasRole('ADMIN_ENTREPRISE')")
        public String adminEntrepriseOnly() {
            return "ok";
        }

        @GetMapping("/marches")
        @PreAuthorize("hasRole('RESP_MARCHES')")
        public String marchesOnly() {
            return "ok";
        }

        @GetMapping("/technique")
        @PreAuthorize("hasRole('RESP_TECHNIQUE')")
        public String techniqueOnly() {
            return "ok";
        }

        @GetMapping("/financier")
        @PreAuthorize("hasRole('RESP_ADMIN_FINANCIER')")
        public String financierOnly() {
            return "ok";
        }

        @GetMapping("/entreprises/{entrepriseId}")
        @PreAuthorize("@tenantSecurity.canAccessEntreprise(#entrepriseId, authentication)")
        public String entrepriseScoped(@PathVariable Long entrepriseId) {
            return "ok-" + entrepriseId;
        }
    }

    @Test
    void shouldReturn401WhenNoJwtProvided() throws Exception {
        mockMvc.perform(get("/api/test-security/admin-plateforme"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowEachOfFiveRolesFromRealmAndResourceAccess() throws Exception {
        mockToken("tok-platform", jwtWithRealmRoles("sub-1", List.of("ADMIN_PLATEFORME"), null));
        mockToken("tok-ent-admin", jwtWithRealmRoles("sub-2", List.of("ADMIN_ENTREPRISE"), 1L));
        mockToken("tok-marches", jwtWithResourceRoles("sub-3", "btp-tender-backend", List.of("RESP_MARCHES"), 1L));
        mockToken("tok-tech", jwtWithResourceRoles("sub-4", "btp-tender-backend", List.of("RESP_TECHNIQUE"), 1L));
        mockToken("tok-fin", jwtWithRealmRoles("sub-5", List.of("RESP_ADMIN_FINANCIER"), 1L));

        mockMvc.perform(get("/api/test-security/admin-plateforme").header("Authorization", "Bearer tok-platform"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/test-security/admin-entreprise").header("Authorization", "Bearer tok-ent-admin"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/test-security/marches").header("Authorization", "Bearer tok-marches"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/test-security/technique").header("Authorization", "Bearer tok-tech"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/test-security/financier").header("Authorization", "Bearer tok-fin"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturn403WhenRoleDoesNotMatchEndpoint() throws Exception {
        mockToken("tok-tech", jwtWithResourceRoles("sub-tech", "btp-tender-backend", List.of("RESP_TECHNIQUE"), 1L));

        mockMvc.perform(get("/api/test-security/admin-plateforme").header("Authorization", "Bearer tok-tech"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/test-security/financier").header("Authorization", "Bearer tok-tech"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldEnforceTenantIsolationBetweenTwoEntreprises() throws Exception {
        mockToken("tok-u1", jwtWithRealmRoles("kc-user-1", List.of("RESP_MARCHES"), 1L));
        when(tenantUserLookup.findEntrepriseIdByKeycloakId("kc-user-1")).thenReturn(Optional.of(1L));

        mockMvc.perform(get("/api/test-security/entreprises/1").header("Authorization", "Bearer tok-u1"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/test-security/entreprises/2").header("Authorization", "Bearer tok-u1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowGlobalAccessForAdminPlateforme() throws Exception {
        mockToken("tok-admin", jwtWithRealmRoles("kc-admin", List.of("ADMIN_PLATEFORME"), null));

        mockMvc.perform(get("/api/test-security/entreprises/1").header("Authorization", "Bearer tok-admin"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/test-security/entreprises/99").header("Authorization", "Bearer tok-admin"))
                .andExpect(status().isOk());
    }

    @Test
    void shouldDenyAccessWhenJwtEntrepriseClaimConflictsWithDatabase() throws Exception {
        mockToken("tok-mismatch", jwtWithRealmRoles("kc-user-1", List.of("ADMIN_ENTREPRISE"), 2L));
        when(tenantUserLookup.findEntrepriseIdByKeycloakId("kc-user-1")).thenReturn(Optional.of(1L));

        mockMvc.perform(get("/api/test-security/entreprises/1").header("Authorization", "Bearer tok-mismatch"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/test-security/entreprises/2").header("Authorization", "Bearer tok-mismatch"))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldDenyAccessWhenUserIsMissingFromDatabaseEvenWithClaim() throws Exception {
        mockToken("tok-unknown", jwtWithRealmRoles("kc-unknown", List.of("ADMIN_ENTREPRISE"), 1L));
        when(tenantUserLookup.findEntrepriseIdByKeycloakId("kc-unknown")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/test-security/entreprises/1").header("Authorization", "Bearer tok-unknown"))
                .andExpect(status().isForbidden());
    }

    private void mockToken(String tokenValue, Jwt jwt) {
        when(jwtDecoder.decode(tokenValue)).thenReturn(jwt);
    }

    private Jwt jwtWithRealmRoles(String subject, List<String> roles, Long entrepriseId) {
        Jwt.Builder builder = Jwt.withTokenValue("token-" + subject)
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("realm_access", Map.of("roles", roles));
        if (entrepriseId != null) {
            builder.claim("entreprise_id", entrepriseId);
        }
        return builder.build();
    }

    private Jwt jwtWithResourceRoles(String subject, String clientId, List<String> roles, Long entrepriseId) {
        Jwt.Builder builder = Jwt.withTokenValue("token-" + subject)
                .header("alg", "RS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("resource_access", Map.of(clientId, Map.of("roles", roles)));
        if (entrepriseId != null) {
            builder.claim("entreprise_id", entrepriseId);
        }
        return builder.build();
    }
}
