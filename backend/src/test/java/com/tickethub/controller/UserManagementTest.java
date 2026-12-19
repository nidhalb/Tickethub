package com.tickethub.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class UserManagementTest {

    private static final String ROOT_ID = "421fd639-3dea-4926-90ea-e4bf67434054";
    private static final String LINA_ID = "b387fec0-9dea-4826-a57a-acefef0ae69c";
    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";
    private static final String SOFIA_ID = "691a48d3-1b4b-404d-8779-0eab784d4c5b";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private KeycloakAdminService keycloakAdminService;

    @Test
    void superUserSeesUserWithPermission() throws Exception {
        when(keycloakAdminService.hasDeletePermission(anyString())).thenReturn(true);

        mockMvc.perform(get("/api/users/" + userId("karim")).with(token(ROOT_ID, "super_user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Karim"))
                .andExpect(jsonPath("$.canDeleteTickets").value(true));
    }

    @Test
    void superUserGivesDeletePermission() throws Exception {
        mockMvc.perform(put("/api/users/" + userId("sofia")).with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update("Sofia", teamId("Réseau"), "AGENT", "ANALYST", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessRole").value("ANALYST"))
                .andExpect(jsonPath("$.canDeleteTickets").value(true));

        verify(keycloakAdminService).setDeletePermission(SOFIA_ID, true);
        verify(keycloakAdminService, never()).setAppRole(anyString(), anyString());
    }

    @Test
    void promotedUserBecomesTeamAdmin() throws Exception {
        mockMvc.perform(put("/api/users/" + userId("sofia")).with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update("Sofia", teamId("Réseau"), "TEAM_ADMIN", "TECHNICIAN", false)))
                .andExpect(status().isOk());

        verify(keycloakAdminService).setAppRole(SOFIA_ID, "team_admin");
        mockMvc.perform(get("/api/teams/" + teamId("Réseau")).with(token(ROOT_ID, "super_user")))
                .andExpect(jsonPath("$.teamAdmin.name").value("Sofia Test"));
    }

    @Test
    void teamAdminUpdatesAgentOfHisTeam() throws Exception {
        mockMvc.perform(put("/api/users/" + userId("karim")).with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update("Karim", teamId("Support"), "AGENT", "TECHNICIAN", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.businessRole").value("TECHNICIAN"));
    }

    @Test
    void teamAdminCannotUpdateAgentOfAnotherTeam() throws Exception {
        mockMvc.perform(put("/api/users/" + userId("sofia")).with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update("Sofia", teamId("Réseau"), "AGENT", "TECHNICIAN", false)))
                .andExpect(status().isForbidden());
    }

    @Test
    void teamAdminCannotPromoteAnAgent() throws Exception {
        mockMvc.perform(put("/api/users/" + userId("karim")).with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update("Karim", teamId("Support"), "TEAM_ADMIN", "SUPPORT", true)))
                .andExpect(status().isForbidden());
    }

    @Test
    void superUserCannotChangeHisOwnRole() throws Exception {
        String body = """
                {"firstName": "Root", "lastName": "Admin", "teamId": %d, "appRole": "AGENT", "businessRole": "SUPPORT"}
                """.formatted(teamId("Support"));

        mockMvc.perform(put("/api/users/" + userId("root")).with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void disabledUserDisappearsFromListsButStaysInDatabase() throws Exception {
        Long karimId = userId("karim");

        mockMvc.perform(delete("/api/users/" + karimId).with(token(LINA_ID, "team_admin")))
                .andExpect(status().isNoContent());

        verify(keycloakAdminService).disableUser(KARIM_ID);
        mockMvc.perform(get("/api/users").with(token(LINA_ID, "team_admin")))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        Boolean active = jdbcTemplate.queryForObject(
                "SELECT active FROM users WHERE id = ? AND deleted_at IS NOT NULL", Boolean.class, karimId);
        assertEquals(false, active);
    }

    @Test
    void deletingTheTeamAdminFreesTheTeam() throws Exception {
        mockMvc.perform(delete("/api/users/" + userId("lina")).with(token(ROOT_ID, "super_user")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/teams/" + teamId("Support")).with(token(ROOT_ID, "super_user")))
                .andExpect(jsonPath("$.teamAdmin").doesNotExist());
    }

    @Test
    void teamAdminCannotDeleteUserOfAnotherTeam() throws Exception {
        mockMvc.perform(delete("/api/users/" + userId("sofia")).with(token(LINA_ID, "team_admin")))
                .andExpect(status().isForbidden());
    }

    @Test
    void agentCannotDeleteUsers() throws Exception {
        mockMvc.perform(delete("/api/users/" + userId("sofia")).with(token(KARIM_ID, "agent")))
                .andExpect(status().isForbidden());
    }

    @Test
    void superUserCannotDeleteHimself() throws Exception {
        mockMvc.perform(delete("/api/users/" + userId("root")).with(token(ROOT_ID, "super_user")))
                .andExpect(status().isBadRequest());
    }

    private String update(String firstName, Long teamId, String appRole, String businessRole, boolean canDelete) {
        return """
                {"firstName": "%s", "lastName": "Test", "teamId": %d, "appRole": "%s",
                 "businessRole": "%s", "canDeleteTickets": %s}
                """.formatted(firstName, teamId, appRole, businessRole, canDelete);
    }

    private Long teamId(String name) {
        return jdbcTemplate.queryForObject("SELECT id FROM teams WHERE name = ?", Long.class, name);
    }

    private Long userId(String username) {
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class,
                username + "@tickethub.local");
    }

    private RequestPostProcessor token(String keycloakId, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
