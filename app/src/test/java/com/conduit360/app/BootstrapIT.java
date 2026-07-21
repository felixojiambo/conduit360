package com.conduit360.app;

import com.conduit360.testing.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the full context against the singleton Postgres container and proves the three
 * Phase 1 wires: Flyway applied the baseline, the startup audit row landed, and the
 * actuator health endpoint reports UP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BootstrapIT extends AbstractPostgresIT {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayAppliedBaselineMigration() {
        Integer applied = jdbcTemplate.queryForObject(
            "select count(*) from flyway_schema_history where success = true",
            Integer.class);
        assertThat(applied).isNotNull().isGreaterThanOrEqualTo(1);

        Integer tables = jdbcTemplate.queryForObject(
            "select count(*) from information_schema.tables"
                + " where table_name in ('audit_log', 'shedlock')",
            Integer.class);
        assertThat(tables).isEqualTo(2);
    }

    @Test
    void startupAuditRowWasRecorded() {
        Integer rows = jdbcTemplate.queryForObject(
            "select count(*) from audit_log where action = 'application.started'",
            Integer.class);
        assertThat(rows).isNotNull().isGreaterThanOrEqualTo(1);
    }

    @Test
    void healthEndpointReportsUp() {
        ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);
        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).contains("UP");
    }
}
