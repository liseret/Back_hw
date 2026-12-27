package app.db;

import app.domain.Player;
import app.domain.PlayerDetails;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
class PlayersListQueryIT extends AbstractDbIT {

    @Autowired
    EntityManagerFactory emf;
    private void createPlayersWithCollections(int n) {
        service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        service.createCard(admin, "Bulbasaur", "GRASS", "COMMON", "art");
        service.createCard(admin, "Psyduck", "WATER", "COMMON", "art");
        service.createCard(admin, "Mew", "PSYCHIC", "LEGENDARY", "art");
        for (int i = 0; i < n; i++) {
            Player p = service.createPlayer(alice, "player" + i);
            for (int d = 0; d < 4; d++) service.draw(alice, p.id());
            service.setFavorite(alice, p.id(), service.collection(alice, p.id()).cards().get(0).card().id());
        }
    }

    private long statementsForList() {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        List<PlayerDetails> list = service.listPlayerDetails(admin, null);
        long statements = stats.getPrepareStatementCount();
        assertThat(list).isNotEmpty();
        assertThat(list).allSatisfy(d -> {
            assertThat(d.cards()).isNotEmpty();
            assertThat(d.favoriteCard()).isNotNull();
        });
        return statements;
    }

    @Test
    void fortyPlayersAreLoadedWithConstantNumberOfStatements() {
        createPlayersWithCollections(40);
        long statements = statementsForList();
        assertThat(service.listPlayerDetails(admin, null)).hasSize(40);
        assertThat(statements).isLessThanOrEqualTo(3);
    }

    @Test
    void numberOfStatementsDoesNotGrowWithListSize() {
        createPlayersWithCollections(5);
        long small = statementsForList();
        for (int i = 5; i < 60; i++) {
            Player p = service.createPlayer(alice, "player" + i);
            service.draw(alice, p.id());
            service.setFavorite(alice, p.id(), service.collection(alice, p.id()).cards().get(0).card().id());
        }
        long large = statementsForList();
        assertThat(large).isEqualTo(small);
    }
}
