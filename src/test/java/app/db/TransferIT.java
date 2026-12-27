package app.db;

import app.domain.Player;
import app.domain.PlayerState;
import app.domain.PokemonCard;
import app.repository.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;


class TransferIT extends AbstractDbIT {

    @MockitoSpyBean
    PlayerRepository playerRepository;

    private int quantity(int playerId, int cardId) {
        return count("select coalesce(sum(quantity), 0) from player_cards where player_id = ? and card_id = ?",
                playerId, cardId);
    }

    @Test
    void transferChangesBothPlayersInDatabase() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player from = service.createPlayer(alice, "ash");
        Player to = service.createPlayer(alice, "misty");
        service.draw(alice, from.id());
        service.draw(alice, from.id());

        service.transferCard(alice, from.id(), to.id(), card.id());

        assertThat(quantity(from.id(), card.id())).isEqualTo(1);
        assertThat(quantity(to.id(), card.id())).isEqualTo(1);
    }

    @Test
    void transferOfLastCopyDeletesRowAndResetsFavorite() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player from = service.createPlayer(alice, "ash");
        Player to = service.createPlayer(alice, "misty");
        service.draw(alice, from.id());
        service.setFavorite(alice, from.id(), card.id());

        service.transferCard(alice, from.id(), to.id(), card.id());

        assertThat(count("select count(*) from player_cards where player_id = ?", from.id())).isZero();
        assertThat(count("select count(*) from players where id = ? and favorite_card_id is null", from.id()))
                .isEqualTo(1);
        assertThat(quantity(to.id(), card.id())).isEqualTo(1);
    }

    @Test
    void failureWhileSavingRecipientRollsBackSendersChange() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player from = service.createPlayer(alice, "ash");
        Player to = service.createPlayer(alice, "misty");
        service.draw(alice, from.id());
        service.setFavorite(alice, from.id(), card.id());


        doCallRealMethod().doThrow(new IllegalStateException("boom")).when(playerRepository).save(any(PlayerState.class));

        assertThatThrownBy(() -> service.transferCard(alice, from.id(), to.id(), card.id())).isInstanceOf(IllegalStateException.class);

        assertThat(quantity(from.id(), card.id())).isEqualTo(1);
        assertThat(quantity(to.id(), card.id())).isZero();
        assertThat(count("select favorite_card_id from players where id = ?", from.id())).isEqualTo(card.id());
    }

    @Test
    void businessErrorLeavesDatabaseUntouched() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player from = service.createPlayer(alice, "ash");

        assertThatThrownBy(() -> service.transferCard(alice, from.id(), 9999, card.id())).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
        assertThat(count("select count(*) from player_cards")).isZero();
    }
}
