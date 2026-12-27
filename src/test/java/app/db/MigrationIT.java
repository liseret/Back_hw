package app.db;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
class MigrationIT {

    private static String createDatabase() throws SQLException {
        String name = "mig_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection c = DriverManager.getConnection(PostgresHolder.POSTGRES.getJdbcUrl(),
                PostgresHolder.POSTGRES.getUsername(), PostgresHolder.POSTGRES.getPassword());
             Statement st = c.createStatement()) {
            st.execute("CREATE DATABASE " + name);
        }
        return "jdbc:postgresql://" + PostgresHolder.POSTGRES.getHost() + ":"
                + PostgresHolder.POSTGRES.getFirstMappedPort() + "/" + name;
    }

    private static Flyway flyway(String url, String target) {
        FluentConfiguration cfg = Flyway.configure()
                .dataSource(url, PostgresHolder.POSTGRES.getUsername(), PostgresHolder.POSTGRES.getPassword())
                .locations("classpath:db/migration");
        if (target != null) cfg.target(target);
        return cfg.load();
    }

    private static Connection connect(String url) throws SQLException {
        return DriverManager.getConnection(url, PostgresHolder.POSTGRES.getUsername(),
                PostgresHolder.POSTGRES.getPassword());
    }

    private static int scalar(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    @Test
    void freshInstallCreatesWholeSchemaAndSeed() throws Exception {
        String url = createDatabase();
        flyway(url, null).migrate();
        try (Connection c = connect(url)) {
            assertThat(scalar(c, "select count(*) from flyway_schema_history where success")).isEqualTo(4);
            assertThat(scalar(c, "select count(*) from users where login = 'admin' and role = 'ADMIN' and password_hash = '!'")).isEqualTo(1);
            assertThat(scalar(c, "select count(*) from information_schema.columns "
                    + "where table_name = 'players' and column_name = 'favorite_card_id'")).isEqualTo(1);
            assertThat(scalar(c, "select count(*) from cards")).isEqualTo(5);
            assertThat(scalar(c, "select count(*) from cards where rarity = 'LEGENDARY'")).isEqualTo(1);
        }
    }

    @Test
    void upgradeKeepsExistingDataAndFillsNewColumn() throws Exception {
        String url = createDatabase();
        flyway(url, "1").migrate();
        int pikachu;
        int ash;
        try (Connection c = connect(url)) {
            pikachu = insertCard(c, "Pikachu", "COMMON");
            int squirtle = insertCard(c, "Squirtle", "COMMON");
            ash = insertPlayer(c, "ash");
            insertEntry(c, ash, squirtle, 1);
            insertEntry(c, ash, pikachu, 3);
        }
        flyway(url, null).migrate();

        try (Connection c = connect(url)) {
            assertThat(scalar(c, "select count(*) from flyway_schema_history where success")).isEqualTo(4);
            assertThat(scalar(c, "select count(*) from players")).isEqualTo(1);
            assertThat(scalar(c, "select count(*) from players p join users u on u.id = p.owner_id " + "where p.id = " + ash + " and u.login = 'admin' and u.role = 'ADMIN'")).isEqualTo(1);
            assertThat(scalar(c, "select quantity from player_cards where player_id = " + ash + " and card_id = " + pikachu)).isEqualTo(3);
            assertThat(scalar(c, "select favorite_card_id from players where id = " + ash)).isEqualTo(pikachu);
            assertThat(scalar(c, "select count(*) from cards where lower(name) = 'pikachu'")).isEqualTo(1);
            assertThat(scalar(c, "select count(*) from cards")).isLessThanOrEqualTo(5);
        }
    }

    private static int insertCard(Connection c, String name, String rarity) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "insert into cards (name, type, rarity, art) values (?, 'TYPE', ?, 'art') returning id")) {
            ps.setString(1, name);
            ps.setString(2, rarity);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static int insertPlayer(Connection c, String name) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("insert into players (name) values (?) returning id")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static void insertEntry(Connection c, int playerId, int cardId, int quantity) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "insert into player_cards (player_id, card_id, quantity) values (?, ?, ?)")) {
            ps.setInt(1, playerId);
            ps.setInt(2, cardId);
            ps.setInt(3, quantity);
            ps.executeUpdate();
        }
    }
}
