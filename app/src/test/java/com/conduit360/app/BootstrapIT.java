package com.conduit360.app;

import com.conduit360.common.audit.AuditEvent;
import com.conduit360.common.audit.AuditService;
import com.conduit360.testing.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Boots the full context against the singleton Postgres container and proves the Phase 1
 * wires: Flyway applied the baseline, the AuditService persists through to Postgres, and
 * the actuator health endpoint reports UP.
 *
 * <p>Two deliberate choices, both Spring Boot 4 consequences:</p>
 * <ul>
 *   <li>Audit persistence is asserted by driving {@link AuditService} directly rather than
 *       looking for the startup row. ApplicationReadyEvent side effects are not reliably
 *       observable under SpringBootTest.</li>
 *   <li>Health is asserted through MockMvc, not TestRestTemplate. In Boot 4 that class
 *       moved to org.springframework.boot.resttestclient, needs an explicit dependency and
 *       @AutoConfigureTestRestTemplate, and is heading for deprecation in favour of
 *       RestTestClient.</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
class BootstrapIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuditService auditService;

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
    void auditServicePersistsToPostgres() {
        auditService.record(AuditEvent.of(
            "test",
            "audit.wire.check",
            "system",
            "bootstrap-it",
            Map.of("phase", "1")));

        Integer rows = jdbcTemplate.queryForObject(
            "select count(*) from audit_log where action = 'audit.wire.check'",
            Integer.class);
        assertThat(rows).isNotNull().isEqualTo(1);
    }

    @Test
    void healthEndpointReportsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }
}
