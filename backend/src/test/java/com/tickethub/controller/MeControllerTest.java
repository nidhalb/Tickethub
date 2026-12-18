package com.tickethub.controller;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.tickethub.config.SecurityConfig;
import com.tickethub.entity.AppRole;
import com.tickethub.entity.BusinessRole;
import com.tickethub.entity.Team;
import com.tickethub.entity.User;
import com.tickethub.repository.TeamRepository;
import com.tickethub.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        Team team = new Team();
        team.setName("Test team");
        teamRepository.save(team);

        User user = new User();
        user.setKeycloakId("test-karim-id");
        user.setName("Karim Test");
        user.setEmail("karim.test@tickethub.local");
        user.setTeam(team);
        user.setAppRole(AppRole.AGENT);
        user.setBusinessRole(BusinessRole.SUPPORT);
        userRepository.save(user);
    }

    @Test
    void returnsProfileOfConnectedAgent() throws Exception {
        mockMvc.perform(get("/api/me").with(token("test-karim-id", "karim", "agent")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("karim"))
                .andExpect(jsonPath("$.roles[0]").value("agent"))
                .andExpect(jsonPath("$.team.name").value("Test team"))
                .andExpect(jsonPath("$.menus").value(not(hasItem("TEAMS"))));
    }

    @Test
    void returns401WithoutToken() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void returns403WhenUserIsNotInDatabase() throws Exception {
        mockMvc.perform(get("/api/me").with(token("unknown-id", "ghost", "agent")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    private RequestPostProcessor token(String keycloakId, String username, String role) {
        return jwt()
                .jwt(jwt -> jwt.subject(keycloakId)
                        .claim("preferred_username", username)
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(SecurityConfig::extractAuthorities);
    }
}
