package com.tickethub.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.tickethub.config.SecurityConfig;

@SpringBootTest
@AutoConfigureMockMvc
class TicketConcurrencyTest {

    private static final String KARIM_ID = "5a51f307-2cf9-427b-a501-ddfcbcd7ab62";
    private static final String NORA_ID = "nora-concurrency-id";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long ticketId;
    private Long karimId;
    private Long noraId;

    @BeforeEach
    void setUp() {
        Long supportId = jdbcTemplate.queryForObject("SELECT id FROM teams WHERE name = 'Support'", Long.class);
        jdbcTemplate.update("""
                INSERT INTO users (keycloak_id, name, email, team_id, app_role, business_role)
                VALUES (?, 'Nora', 'nora.concurrency@tickethub.local', ?, 'AGENT', 'SUPPORT')
                """, NORA_ID, supportId);
        noraId = jdbcTemplate.queryForObject("SELECT id FROM users WHERE keycloak_id = ?", Long.class, NORA_ID);
        karimId = jdbcTemplate.queryForObject("SELECT id FROM users WHERE keycloak_id = ?", Long.class, KARIM_ID);
        ticketId = jdbcTemplate.queryForObject("SELECT id FROM tickets WHERE title = 'Demande de second écran'", Long.class);
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("UPDATE tickets SET assignee_id = NULL WHERE id = ?", ticketId);
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", noraId);
    }

    @Test
    void twoAgentsAssigningAtTheSameTimeOnlyOneGetsTheTicket() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<Integer> karim = executor.submit(() -> assignToMyself(start, KARIM_ID, karimId));
        Future<Integer> nora = executor.submit(() -> assignToMyself(start, NORA_ID, noraId));
        start.countDown();

        List<Integer> statuses = new ArrayList<>(List.of(karim.get(), nora.get()));
        executor.shutdown();

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);

        Long assignee = jdbcTemplate.queryForObject("SELECT assignee_id FROM tickets WHERE id = ?", Long.class, ticketId);
        Long winner = karim.get() == 200 ? karimId : noraId;
        assertThat(assignee).isEqualTo(winner);
    }

    private int assignToMyself(CountDownLatch start, String keycloakId, Long userId) throws Exception {
        start.await();
        return mockMvc.perform(patch("/api/tickets/" + ticketId + "/assign")
                        .with(jwt().jwt(jwt -> jwt.subject(keycloakId)
                                        .claim("realm_access", Map.of("roles", List.of("agent"))))
                                .authorities(SecurityConfig::extractAuthorities))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"agentId\": " + userId + "}"))
                .andReturn().getResponse().getStatus();
    }
}
