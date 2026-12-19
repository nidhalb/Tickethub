package com.tickethub.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.tickethub.config.SecurityConfig;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TicketManagementTest {

    private static final String ROOT_ID = "421fd639-3dea-4926-90ea-e4bf67434054";
    private static final String LINA_ID = "b387fec0-9dea-4826-a57a-acefef0ae69c";
    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";
    private static final String SOFIA_ID = "691a48d3-1b4b-404d-8779-0eab784d4c5b";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void agentCreatesTicketForHisTeam() throws Exception {
        String body = """
                {"title": "Souris cassée", "description": "La molette ne marche plus", "priority": "LOW"}
                """;
        mockMvc.perform(post("/api/tickets").with(token(KARIM_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.team.name").value("Support"))
                .andExpect(jsonPath("$.creator.name").value("Karim"))
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    void agentCannotCreateTicketForAnotherTeam() throws Exception {
        String body = """
                {"title": "Test", "description": "Test", "priority": "LOW", "teamId": %d}
                """.formatted(teamId("Réseau"));
        mockMvc.perform(post("/api/tickets").with(token(KARIM_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void superUserMustChooseTeam() throws Exception {
        String body = """
                {"title": "Test", "description": "Test", "priority": "LOW"}
                """;
        mockMvc.perform(post("/api/tickets").with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void titleIsRequiredAndLimitedTo120() throws Exception {
        String blank = """
                {"title": " ", "description": "Test", "priority": "LOW"}
                """;
        mockMvc.perform(post("/api/tickets").with(token(KARIM_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON).content(blank))
                .andExpect(status().isBadRequest());

        String tooLong = """
                {"title": "%s", "description": "Test", "priority": "LOW"}
                """.formatted("a".repeat(121));
        mockMvc.perform(post("/api/tickets").with(token(KARIM_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON).content(tooLong))
                .andExpect(status().isBadRequest());
    }

    @Test
    void agentUpdatesTicketOfHisTeam() throws Exception {
        Long id = ticketId("Webcam non détectée");
        String body = """
                {"title": "Webcam HS", "description": "Plus aucune image", "priority": "HIGH"}
                """;
        mockMvc.perform(put("/api/tickets/" + id).with(token(KARIM_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Webcam HS"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void agentCannotUpdateTicketOfAnotherTeam() throws Exception {
        Long id = ticketId("Webcam non détectée");
        String body = """
                {"title": "Hacked", "description": "Hacked", "priority": "LOW"}
                """;
        mockMvc.perform(put("/api/tickets/" + id).with(token(SOFIA_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void forbiddenTransitionIsRefused() throws Exception {
        Long openTicket = ticketId("Demande de second écran");
        mockMvc.perform(changeStatus(openTicket, "DONE").with(token(KARIM_ID, "agent")))
                .andExpect(status().isBadRequest());

        Long doneTicket = ticketId("Clavier défectueux");
        mockMvc.perform(changeStatus(doneTicket, "OPEN").with(token(KARIM_ID, "agent")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotStartTicketWithoutAgent() throws Exception {
        Long id = ticketId("Demande de second écran");
        mockMvc.perform(changeStatus(id, "IN_PROGRESS").with(token(KARIM_ID, "agent")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fullLifecycle() throws Exception {
        Long id = ticketId("Demande de second écran");
        Long karimId = userId("karim@tickethub.local");

        mockMvc.perform(assign(id, karimId).with(token(KARIM_ID, "agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.name").value("Karim"));
        mockMvc.perform(changeStatus(id, "IN_PROGRESS").with(token(KARIM_ID, "agent")))
                .andExpect(status().isOk());
        mockMvc.perform(changeStatus(id, "DONE").with(token(KARIM_ID, "agent")))
                .andExpect(status().isOk());
        mockMvc.perform(changeStatus(id, "IN_PROGRESS").with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void agentCanOnlyAssignToHimself() throws Exception {
        Long id = ticketId("Demande de second écran");
        Long noraId = createSupportAgent();
        mockMvc.perform(assign(id, noraId).with(token(KARIM_ID, "agent")))
                .andExpect(status().isForbidden());
    }

    @Test
    void agentCannotTakeTicketAssignedToSomeoneElse() throws Exception {
        Long id = ticketId("Webcam non détectée");
        Long noraId = createSupportAgent();
        mockMvc.perform(assign(id, noraId).with(token("nora-test-id", "agent")))
                .andExpect(status().isConflict());
    }

    @Test
    void teamAdminCanReassign() throws Exception {
        Long id = ticketId("Webcam non détectée");
        Long noraId = createSupportAgent();
        mockMvc.perform(assign(id, noraId).with(token(LINA_ID, "team_admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.name").value("Nora"));
    }

    @Test
    void cannotAssignAgentOfAnotherTeam() throws Exception {
        Long id = ticketId("Demande de second écran");
        Long sofiaId = userId("sofia@tickethub.local");
        mockMvc.perform(assign(id, sofiaId).with(token(LINA_ID, "team_admin")))
                .andExpect(status().isBadRequest());
    }

    private Long createSupportAgent() {
        jdbcTemplate.update("""
                INSERT INTO users (keycloak_id, name, email, team_id, app_role, business_role)
                VALUES ('nora-test-id', 'Nora', 'nora@tickethub.local', ?, 'AGENT', 'SUPPORT')
                """, teamId("Support"));
        return userId("nora@tickethub.local");
    }

    private MockHttpServletRequestBuilder changeStatus(Long id, String status) {
        return patch("/api/tickets/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + status + "\"}");
    }

    private MockHttpServletRequestBuilder assign(Long id, Long agentId) {
        return patch("/api/tickets/" + id + "/assign")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"agentId\": " + agentId + "}");
    }

    private Long teamId(String name) {
        return jdbcTemplate.queryForObject("SELECT id FROM teams WHERE name = ?", Long.class, name);
    }

    private Long ticketId(String title) {
        return jdbcTemplate.queryForObject("SELECT id FROM tickets WHERE title = ?", Long.class, title);
    }

    private Long userId(String email) {
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private RequestPostProcessor token(String keycloakId, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
