package com.conduit360.testing;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base class for integration tests needing the singleton Postgres container. Wires the
 * container's coordinates into the Spring environment; subclasses add @SpringBootTest
 * (and friends) themselves. DynamicPropertySource on a superclass is honored by Spring
 * Test, so extending this class is all a test needs to do.
 */
public abstract class AbstractPostgresIT {

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresTestContainer.CONTAINER::getJdbcUrl);
        registry.add("spring.datasource.username", PostgresTestContainer.CONTAINER::getUsername);
        registry.add("spring.datasource.password", PostgresTestContainer.CONTAINER::getPassword);
    }
}
