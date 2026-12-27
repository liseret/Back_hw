package app.service;

import app.domain.*;
import app.domain.exception.ConflictException;
import app.domain.exception.NotFoundException;
import app.domain.exception.ValidationException;
import app.repository.InMemoryCardRepository;
import app.repository.InMemoryPlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GameServiceRelationsTest {

    private static final Actor ADMIN = new Actor(1, true);
    private static final Actor USER = new Actor(2, false);

    private InMemoryCardRepository cardRepo;
    private InMemoryPlayerRepository playerRepo;
    private GameService service;

    @BeforeEach
    void setUp() {
        cardRepo = new InMemoryCardRepository();
        playerRepo = new InMemoryPlayerRepository();
        service = new GameService(cardRepo, playerRepo, new Random(1));
    }

    private PokemonCard singleCardWithOwner(Player owner, int copies) {
        PokemonCard card = service.createCard(ADMIN, "Pikachu", "ELECTRIC", "COMMON", "art");
        for (int i = 0; i < copies; i++) service.draw(USER, owner.id());
        return card;
    }


    @Test
    void setFavorite_ownedCard() {
        Player p = service.createPlayer(USER, "ash");
        PokemonCard card = singleCardWithOwner(p, 1);

        Player updated = service.setFavorite(USER, p.id(), card.id());

        assertThat(updated.favoriteCardId()).isEqualTo(card.id());
        assertThat(service.getPlayer(USER, p.id()).favoriteCardId()).isEqualTo(card.id());
    }

    @Test
    void setFavorite_cardNotOwned() {
        Player p = service.createPlayer(USER, "ash");
        PokemonCard card = service.createCard(ADMIN, "Pikachu", "ELECTRIC", "COMMON", "art");

        assertThatThrownBy(() -> service.setFavorite(USER, p.id(), card.id()))
                .isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_OWNED");
        assertThat(service.getPlayer(USER, p.id()).favoriteCardId()).isNull();
    }

    @Test
    void setFavorite_unknownCard() {
        Player p = service.createPlayer(USER, "ash");

        assertThatThrownBy(() -> service.setFavorite(USER, p.id(), 999))
                .isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_FOUND");
    }

    @Test
    void setFavorite_unknownPlayer() {
        assertThatThrownBy(() -> service.setFavorite(USER, 999, 1))
                .isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
    }

    @Test
    void clearFavorite_removesLink() {
        Player p = service.createPlayer(USER, "ash");
        PokemonCard card = singleCardWithOwner(p, 1);
        service.setFavorite(USER, p.id(), card.id());

        assertThat(service.clearFavorite(USER, p.id()).favoriteCardId()).isNull();
    }

    @Test
    void deleteCard_favoriteOfPlayerIsProtected() {
        Player p = service.createPlayer(USER, "ash");
        PokemonCard card = singleCardWithOwner(p, 1);
        service.setFavorite(USER, p.id(), card.id());

        assertThatThrownBy(() -> service.deleteCard(ADMIN, card.id()))
                .isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_IN_COLLECTION");
    }


    @Test
    void transfer_movesOneCopy() {
        Player from = service.createPlayer(USER, "ash");
        Player to = service.createPlayer(USER, "misty");
        PokemonCard card = singleCardWithOwner(from, 2);

        TransferResult result = service.transferCard(USER, from.id(), to.id(), card.id());

        assertThat(result.fromQuantity()).isEqualTo(1);
        assertThat(result.toQuantity()).isEqualTo(1);
        assertThat(service.getPlayer(USER, from.id()).collection()).containsEntry(card.id(), 1);
        assertThat(service.getPlayer(USER, to.id()).collection()).containsEntry(card.id(), 1);
    }

    @Test
    void transfer_lastCopyRemovesCardAndResetsFavorite() {
        Player from = service.createPlayer(USER, "ash");
        Player to = service.createPlayer(USER, "misty");
        PokemonCard card = singleCardWithOwner(from, 1);
        service.setFavorite(USER, from.id(), card.id());

        service.transferCard(USER, from.id(), to.id(), card.id());

        Player after = service.getPlayer(USER, from.id());
        assertThat(after.collection()).doesNotContainKey(card.id());
        assertThat(after.favoriteCardId()).isNull();
    }

    @Test
    void transfer_keepsFavoriteWhileCopiesRemain() {
        Player from = service.createPlayer(USER, "ash");
        Player to = service.createPlayer(USER, "misty");
        PokemonCard card = singleCardWithOwner(from, 2);
        service.setFavorite(USER, from.id(), card.id());

        service.transferCard(USER, from.id(), to.id(), card.id());

        assertThat(service.getPlayer(USER, from.id()).favoriteCardId()).isEqualTo(card.id());
    }

    @Test
    void transfer_cardNotOwned_changesNothing() {
        Player from = service.createPlayer(USER, "ash");
        Player to = service.createPlayer(USER, "misty");
        PokemonCard card = service.createCard(ADMIN, "Pikachu", "ELECTRIC", "COMMON", "art");

        assertThatThrownBy(() -> service.transferCard(USER, from.id(), to.id(), card.id()))
                .isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_OWNED");
        assertThat(service.getPlayer(USER, to.id()).collection()).isEmpty();
    }

    @Test
    void transfer_toSamePlayer() {
        Player p = service.createPlayer(USER, "ash");
        PokemonCard card = singleCardWithOwner(p, 1);

        assertThatThrownBy(() -> service.transferCard(USER, p.id(), p.id(), card.id()))
                .isInstanceOf(ValidationException.class).hasFieldOrPropertyWithValue("code", "SAME_PLAYER");
    }

    @Test
    void transfer_unknownRecipient() {
        Player from = service.createPlayer(USER, "ash");
        PokemonCard card = singleCardWithOwner(from, 1);

        assertThatThrownBy(() -> service.transferCard(USER, from.id(), 999, card.id()))
                .isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
        assertThat(service.getPlayer(USER, from.id()).collection()).containsEntry(card.id(), 1);
    }

    @Test
    void transfer_unknownCard() {
        Player from = service.createPlayer(USER, "ash");
        Player to = service.createPlayer(USER, "misty");

        assertThatThrownBy(() -> service.transferCard(USER, from.id(), to.id(), 999))
                .isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_FOUND");
    }



    @Test
    void listPlayerDetails_containsFavoriteAndCollection() {
        Player p = service.createPlayer(USER, "ash");
        PokemonCard card = singleCardWithOwner(p, 3);
        service.setFavorite(USER, p.id(), card.id());

        List<PlayerDetails> list = service.listPlayerDetails(USER, null);

        assertThat(list).hasSize(1);
        assertThat(list.get(0).favoriteCard().name()).isEqualTo("Pikachu");
        assertThat(list.get(0).cards()).hasSize(1);
        assertThat(list.get(0).cards().get(0).quantity()).isEqualTo(3);
    }

    @Test
    void listPlayerDetails_filterByName() {
        service.createPlayer(USER, "ash");
        service.createPlayer(USER, "misty");

        assertThat(service.listPlayerDetails(USER, "mis")).extracting(PlayerDetails::name).containsExactly("misty");
    }

    @Test
    void listPlayerDetails_loadsCardsInOneBatchNotPerPlayer() {
        service.createCard(ADMIN, "Pikachu", "ELECTRIC", "COMMON", "art");
        service.createCard(ADMIN, "Bulbasaur", "GRASS", "COMMON", "art");
        for (int i = 0; i < 40; i++) {
            Player p = service.createPlayer(USER, "player" + i);
            service.draw(USER, p.id());
        }
        cardRepo.findByIdCalls = 0;
        cardRepo.findAllByIdsCalls = 0;
        playerRepo.findAllCalls = 0;

        List<PlayerDetails> list = service.listPlayerDetails(USER, null);

        assertThat(list).hasSize(40);
        assertThat(playerRepo.findAllCalls).isEqualTo(1);
        assertThat(cardRepo.findAllByIdsCalls).isEqualTo(1);
        assertThat(cardRepo.findByIdCalls).isZero();
    }

    @Test
    void getPlayerDetails_unknownPlayer() {
        assertThatThrownBy(() -> service.getPlayerDetails(USER, 999))
                .isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
    }
}
