package app.db;

import app.domain.Player;
import app.domain.PlayerDetails;
import app.domain.PokemonCard;
import app.domain.exception.NotFoundException;
import app.service.GameService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
class DatabaseIT {
    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("""
        TRUNCATE TABLE player_cards, players, cards
        RESTART IDENTITY CASCADE
        """);
    }

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    GameService service;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManagerFactory emf;

    @Test
    void testMigrations() {
        Integer migrationsCount = jdbc.queryForObject("select count(*) from flyway_schema_history", Integer.class);
        assertThat(migrationsCount).isEqualTo(3);
    }

    @Test
    void testSaveRelations() {
        PokemonCard card = service.createCard("Pikachu_s", "ELECTRIC", "COMMON", "art");
        Player player = service.createPlayer("lol");
        service.draw(player.id());
        service.setFavorite(player.id(), card.id());
        Integer qty = jdbc.queryForObject("select quantity from player_cards where player_id = ?", Integer.class, player.id());
        Integer fav = jdbc.queryForObject("select favorite_card_id from players where id = ?", Integer.class, player.id());
        assertThat(qty).isEqualTo(1);
        assertThat(fav).isEqualTo(card.id());
    }

    @Test
    void testTransferCard() {
        PokemonCard card = service.createCard("Pikachu_t", "ELECTRIC", "COMMON", "art");
        Player from = service.createPlayer("lol");
        Player to = service.createPlayer("kek");
        service.draw(from.id());
        service.transferCard(from.id(), to.id(), card.id());
        assertThat(service.collection(from.id()).cards()).isEmpty();
        assertThat(service.collection(to.id()).cards()).hasSize(1);
    }
    @Test
    void testTransferRollback() {
        PokemonCard card = service.createCard("Pikachu_tr", "ELECTRIC", "COMMON", "art");
        Player from = service.createPlayer("lol");
        service.draw(from.id());
        assertThatThrownBy(() -> service.transferCard(from.id(), 999, card.id())).isInstanceOf(NotFoundException.class);
        assertThat(service.collection(from.id()).cards()).hasSize(1);
    }
    @Test
    void testNoNPlusOne() {
        PokemonCard card = service.createCard("Pikachu_np", "ELECTRIC", "COMMON", "art");
        for (int i = 0; i < 40; i++) {
            Player p = service.createPlayer("player" + i);
            service.draw(p.id());
        }
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        List<PlayerDetails> list = service.listPlayerDetails(null);
        assertThat(list).hasSize(40);
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(3);
    }
}