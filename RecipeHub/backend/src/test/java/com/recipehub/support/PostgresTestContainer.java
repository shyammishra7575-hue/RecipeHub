package com.recipehub.support;

import org.testcontainers.containers.PostgreSQLContainer;

/** One PostgreSQL container shared by all integration tests in the JVM (started on first use). */
public final class PostgresTestContainer {
    public static final PostgreSQLContainer<?> INSTANCE = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("recipehub_test")
            .withUsername("test")
            .withPassword("test");

    static {
        INSTANCE.start();
    }

    private PostgresTestContainer() {}
}
