package app.db;

import app.domain.Player;
import app.domain.PokemonCard;
import app.domain.exception.ConflictException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrencyIT extends AbstractDbIT {

    private static final int TIMEOUT_SECONDS = 60;
    private <T> List<Object> runTogether(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        try {
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        return task.call();
                    } catch (Throwable t) {
                        return t;
                    }
                }));
            }
            assertThat(ready.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<Object> results = new ArrayList<>();
            for (Future<Object> f : futures) results.add(f.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private static long failures(List<Object> results) {
        return results.stream().filter(r -> r instanceof Throwable).count();
    }

    @Test
    void parallelDrawsOfOnePlayerLoseNothing() throws Exception {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player player = service.createPlayer(alice, "ash");
        int draws = 30;

        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < draws; i++) tasks.add(() -> service.draw(alice, player.id()));
        List<Object> results = runTogether(tasks);

        assertThat(failures(results)).as(results.toString()).isZero();
        assertThat(count("select quantity from player_cards where player_id = ? and card_id = ?", player.id(), card.id()))
                .isEqualTo(draws);
    }

    @Test
    void parallelTransfersBothWaysNeitherLoseNorDuplicateCardsNorDeadlock() throws Exception {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player a = service.createPlayer(alice, "ash");
        Player b = service.createPlayer(bob, "gary");
        int total = 10;
        for (int i = 0; i < total; i++) service.draw(alice, a.id());

        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            tasks.add(() -> service.transferCard(alice, a.id(), b.id(), card.id()));
            tasks.add(() -> service.transferCard(bob, b.id(), a.id(), card.id()));
        }
        List<Object> results = runTogether(tasks);
        for (Object r : results) {
            if (r instanceof Throwable t) assertThat(t).isInstanceOf(ConflictException.class);
        }
        int qa = count("select coalesce(sum(quantity), 0) from player_cards where player_id = ?", a.id());
        int qb = count("select coalesce(sum(quantity), 0) from player_cards where player_id = ?", b.id());
        assertThat(qa).isGreaterThanOrEqualTo(0);
        assertThat(qb).isGreaterThanOrEqualTo(0);
        assertThat(qa + qb).isEqualTo(total);
    }

    @Test
    void parallelCardCreationRespectsCatalogLimit() throws Exception {
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            String name = "Card" + i;
            tasks.add(() -> service.createCard(admin, name, "TYPE", "COMMON", "art"));
        }
        List<Object> results = runTogether(tasks);

        long ok = results.stream().filter(r -> !(r instanceof Throwable)).count();
        assertThat(ok).isEqualTo(5);
        assertThat(count("select count(*) from cards")).isEqualTo(5);
        results.stream().filter(r -> r instanceof Throwable)
                .forEach(t -> assertThat((Throwable) t).isInstanceOf(ConflictException.class)
                        .hasFieldOrPropertyWithValue("code", "CARD_LIMIT"));
    }

    @Test
    void parallelCreationOfLegendaryCardsLeavesExactlyOne() throws Exception {
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String name = "Legend" + i;
            tasks.add(() -> service.createCard(admin, name, "TYPE", "LEGENDARY", "art"));
        }
        List<Object> results = runTogether(tasks);

        assertThat(results.stream().filter(r -> !(r instanceof Throwable)).count()).isEqualTo(1);
        assertThat(count("select count(*) from cards where rarity = 'LEGENDARY'")).isEqualTo(1);
    }

    @Test
    void parallelRegistrationsWithSameLoginCreateOneAccount() throws Exception {
        List<Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String login = i % 2 == 0 ? "samelogin" : "SameLogin";
            tasks.add(() -> userService.register(login, "password1"));
        }
        List<Object> results = runTogether(tasks);

        assertThat(results.stream().filter(r -> !(r instanceof Throwable)).count()).isEqualTo(1);
        results.stream().filter(r -> r instanceof Throwable)
                .forEach(t -> assertThat((Throwable) t).isInstanceOf(ConflictException.class));
        assertThat(count("select count(*) from users where lower(login) = 'samelogin'")).isEqualTo(1);
    }

    @Test
    void parallelDemotionOfTwoAdminsLeavesAtLeastOne() throws Exception {
        var second = createUser("second", true);
        AtomicInteger ok = new AtomicInteger();

        List<Callable<Object>> tasks = List.of(
                () -> { var r = userService.setRole(admin, second.userId(), "USER"); ok.incrementAndGet(); return r; },
                () -> { var r = userService.setRole(second, admin.userId(), "USER"); ok.incrementAndGet(); return r; });
        runTogether(tasks);

        assertThat(count("select count(*) from users where role = 'ADMIN'")).isGreaterThanOrEqualTo(1);
    }
}
