package com.tickethub.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.tickethub.config.SecurityConfig;
import com.tickethub.service.KeycloakAdminService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserControllerTest {

    private static final String ROOT_ID = "421fd639-3dea-4926-90ea-e4bf67434054";
    private static final String LINA_ID = "b387fec0-9dea-4826-a57a-acefef0ae69c";
    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private KeycloakAdminService keycloakAdminService;

    @Test
    void superUserCreatesAnAgentInKeycloakAndDatabase() throws Exception {
        when(keycloakAdminService.createUser(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("new-keycloak-id");

        mockMvc.perform(post("/api/users").with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newUser("yanis", teamId("Réseau"), "AGENT")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Yanis Test"))
                .andExpect(jsonPath("$.team.name").value("Réseau"));

        verify(keycloakAdminService).setAppRole("new-keycloak-id", "agent");
        verify(keycloakAdminService).sendSetPasswordEmail("new-keycloak-id");
    }

    @Test
    void teamAdminCreatesAnAgentInHisTeam() throws Exception {
        when(keycloakAdminService.createUser(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("new-keycloak-id");

        mockMvc.perform(post("/api/users").with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newUser("yanis", teamId("Support"), "AGENT")))
                .andExpect(status().isCreated());
    }

    @Test
    void teamAdminCannotCreateInAnotherTeam() throws Exception {
        mockMvc.perform(post("/api/users").with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newUser("yanis", teamId("Réseau"), "AGENT")))
                .andExpect(status().isForbidden());

        verify(keycloakAdminService, never()).createUser(any(), any(), any(), any());
    }

    @Test
    void teamAdminCannotCreateAnotherAdmin() throws Exception {
        mockMvc.perform(post("/api/users").with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newUser("yanis", teamId("Support"), "TEAM_ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void agentCannotCreateUsers() throws Exception {
        mockMvc.perform(post("/api/users").with(token(KARIM_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newUser("yanis", teamId("Support"), "AGENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotReuseAnExistingEmail() throws Exception {
        String body = """
                {"username": "karim2", "email": "karim@tickethub.local", "firstName": "Karim", "lastName": "Bis",
                 "teamId": %d, "appRole": "AGENT", "businessRole": "SUPPORT"}
                """.formatted(teamId("Support"));

        mockMvc.perform(post("/api/users").with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void newTeamAdminBecomesAdminOfAnEmptyTeam() throws Exception {
        when(keycloakAdminService.createUser(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("new-keycloak-id");
        Long devTeam = teamId("Développement");

        mockMvc.perform(post("/api/users").with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newUser("yanis", devTeam, "TEAM_ADMIN")))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/teams/" + devTeam).with(token(ROOT_ID, "super_user")))
                .andExpect(jsonPath("$.teamAdmin.name").value("Yanis Test"));
    }

    @Test
    void teamAdminListsOnlyHisTeamMembers() throws Exception {
        mockMvc.perform(get("/api/users").with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2));
    }

    @Test
    void agentCannotListUsers() throws Exception {
        mockMvc.perform(get("/api/users").with(token(KARIM_ID, "agent")))
                .andExpect(status().isForbidden());
    }

    private String newUser(String username, Long teamId, String appRole) {
        return """
                {"username": "%s", "email": "%s@tickethub.local", "firstName": "Yanis", "lastName": "Test",
                 "teamId": %d, "appRole": "%s", "businessRole": "TECHNICIAN", "canDeleteTickets": false}
                """.formatted(username, username, teamId, appRole);
    }

    private Long teamId(String name) {
        return jdbcTemplate.queryForObject("SELECT id FROM teams WHERE name = ?", Long.class, name);
    }

    private RequestPostProcessor token(String keycloakId, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
