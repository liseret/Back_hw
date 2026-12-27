package app.db;

import app.domain.Player;
import app.domain.PlayerDetails;
import app.domain.PokemonCard;
import app.domain.exception.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RelationsIT extends AbstractDbIT {

    @Test
    void drawIsStoredInDatabase() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player player = service.createPlayer(alice, "ash");

        service.draw(alice, player.id());
        service.draw(alice, player.id());

        assertThat(count("select quantity from player_cards where player_id = ? and card_id = ?", player.id(), card.id()))
                .isEqualTo(2);
        assertThat(service.collection(alice, player.id()).cards()).hasSize(1);
        assertThat(service.collection(alice, player.id()).cards().get(0).quantity()).isEqualTo(2);
    }

    @Test
    void cardAndPlayerAreReadBackFromDatabase() {
        PokemonCard card = service.createCard(admin, "Mew", "PSYCHIC", "legendary", "line1\nline2");

        assertThat(service.getCard(card.id())).isEqualTo(card);
        assertThat(card.rarity()).isEqualTo("LEGENDARY");
        assertThat(count("select count(*) from cards")).isEqualTo(1);
    }

    @Test
    void favoriteCardIsStoredAsForeignKeyAndVisibleInDetails() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player player = service.createPlayer(alice, "ash");
        service.draw(alice, player.id());

        service.setFavorite(alice, player.id(), card.id());

        assertThat(count("select favorite_card_id from players where id = ?", player.id())).isEqualTo(card.id());
        PlayerDetails details = service.getPlayerDetails(alice, player.id());
        assertThat(details.favoriteCard().name()).isEqualTo("Pikachu");
        assertThat(details.cards()).hasSize(1);
    }

    @Test
    void favoriteOfCardNotInCollectionIsRejectedAndNothingStored() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player player = service.createPlayer(alice, "ash");

        assertThatThrownBy(() -> service.setFavorite(alice, player.id(), card.id())).isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_OWNED");
        assertThat(count("select count(*) from players where id = ? and favorite_card_id is null", player.id())).isEqualTo(1);
    }

    @Test
    void cardUsedByPlayerCannotBeDeleted() {
        PokemonCard card = service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player player = service.createPlayer(alice, "ash");
        service.draw(alice, player.id());

        assertThatThrownBy(() -> service.deleteCard(admin, card.id())).isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_IN_COLLECTION");
        assertThat(count("select count(*) from cards")).isEqualTo(1);
    }

    @Test
    void deletingPlayerRemovesTheirCollectionRows() {
        service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        Player player = service.createPlayer(alice, "ash");
        service.draw(alice, player.id());
        assertThat(count("select count(*) from player_cards")).isEqualTo(1);
        service.deletePlayer(alice, player.id());
        assertThat(count("select count(*) from player_cards")).isZero();
        assertThat(count("select count(*) from cards")).isEqualTo(1);
    }

    @Test
    void databaseRejectsLinkToMissingCard() {
        Player player = service.createPlayer(alice, "ash");

        assertThatThrownBy(() -> jdbc.update(
                "insert into player_cards (player_id, card_id, quantity) values (?, 9999, 1)", player.id())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsFavoriteThatIsNotACard() {
        Player player = service.createPlayer(alice, "ash");
        assertThatThrownBy(() -> jdbc.update("update players set favorite_card_id = 9999 where id = ?", player.id())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseAllowsOnlyOneLegendaryCard() {
        service.createCard(admin, "Mew", "PSYCHIC", "LEGENDARY", "art");
        assertThatThrownBy(() -> jdbc.update(
                "insert into cards (name, type, rarity, art) values ('Mewtwo', 'PSYCHIC', 'LEGENDARY', 'art')")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsDuplicateNamesIgnoringCase() {
        service.createCard(admin, "Pikachu", "ELECTRIC", "COMMON", "art");
        assertThatThrownBy(() -> jdbc.update(
                "insert into cards (name, type, rarity, art) values ('PIKACHU', 'ELECTRIC', 'COMMON', 'art')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
