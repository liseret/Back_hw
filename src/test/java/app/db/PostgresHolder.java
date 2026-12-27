package app.db;

import org.testcontainers.postgresql.PostgreSQLContainer;

final class PostgresHolder {
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

    static {
        POSTGRES.start();
    }

    private PostgresHolder() {
    }
}
