package com.tickethub.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.tickethub.config.SecurityConfig;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TeamManagementTest {

    private static final String ROOT_ID = "421fd639-3dea-4926-90ea-e4bf67434054";
    private static final String LINA_ID = "b387fec0-9dea-4826-a57a-acefef0ae69c";
    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void superUserCreatesThenDeletesAnEmptyTeam() throws Exception {
        String response = mockMvc.perform(post("/api/teams").with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Sécurité\", \"description\": \"Équipe sécurité\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Sécurité"))
                .andReturn().getResponse().getContentAsString();

        Integer newId = JsonPath.read(response, "$.id");

        mockMvc.perform(delete("/api/teams/" + newId).with(token(ROOT_ID, "super_user")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/teams/" + newId).with(token(ROOT_ID, "super_user")))
                .andExpect(status().isNotFound());
    }

    @Test
    void cannotDeleteTeamWithTicketsOrMembers() throws Exception {
        mockMvc.perform(delete("/api/teams/" + teamId("Support")).with(token(ROOT_ID, "super_user")))
                .andExpect(status().isConflict());
    }

    @Test
    void cannotCreateTeamWithExistingName() throws Exception {
        mockMvc.perform(post("/api/teams").with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"support\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void cannotCreateTeamWithoutName() throws Exception {
        mockMvc.perform(post("/api/teams").with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void agentCannotCreateTeam() throws Exception {
        mockMvc.perform(post("/api/teams").with(token(KARIM_ID, "agent"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Hackers\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void teamAdminUpdatesHisTeam() throws Exception {
        mockMvc.perform(put("/api/teams/" + teamId("Support")).with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Support\", \"description\": \"Nouvelle description\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Nouvelle description"));
    }

    @Test
    void teamAdminCannotUpdateAnotherTeam() throws Exception {
        mockMvc.perform(put("/api/teams/" + teamId("Réseau")).with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Réseau\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void teamAdminCannotChangeTheTeamAdmin() throws Exception {
        mockMvc.perform(put("/api/teams/" + teamId("Support")).with(token(LINA_ID, "team_admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Support\", \"teamAdminId\": " + userId("karim") + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void superUserSetsTeamAdminFromMembers() throws Exception {
        mockMvc.perform(put("/api/teams/" + teamId("Réseau")).with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Réseau\", \"teamAdminId\": " + userId("sofia") + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamAdmin.name").value("Sofia"));
    }

    @Test
    void teamAdminMustBeAMemberOfTheTeam() throws Exception {
        mockMvc.perform(put("/api/teams/" + teamId("Réseau")).with(token(ROOT_ID, "super_user"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Réseau\", \"teamAdminId\": " + userId("karim") + "}"))
                .andExpect(status().isBadRequest());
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
