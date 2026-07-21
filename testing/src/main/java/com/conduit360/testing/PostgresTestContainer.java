package com.conduit360.testing;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Singleton Postgres container, started once per JVM and shared by every integration
 * test. Uses the same pgvector/pgvector:pg18 image as docker-compose.local.yml so tests
 * and local runs exercise identical database semantics. Ryuk reaps the container when
 * the JVM exits; tests never stop it themselves.
 *
 * <p>Testcontainers 2.x note: the artifact is org.testcontainers:testcontainers-postgresql
 * and the container class lives in org.testcontainers.postgresql.</p>
 */
public final class PostgresTestContainer {

    private static final DockerImageName IMAGE =
        DockerImageName.parse("pgvector/pgvector:pg18").asCompatibleSubstituteFor("postgres");

    public static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer(IMAGE)
        .withDatabaseName("conduit360")
        .withUsername("conduit360")
        .withPassword("conduit360-test-only");

    static {
        CONTAINER.start();
    }

    private PostgresTestContainer() {
    }
}
