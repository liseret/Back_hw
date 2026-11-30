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
        PokemonCard card = service.createCard("Pikachu", "ELECTRIC", "COMMON", "art");
        for (int i = 0; i < copies; i++) service.draw(owner.id());
        return card;
    }

    @Test
    void setFavorite_ownedCard() {
        Player p = service.createPlayer("lol");
        PokemonCard card = singleCardWithOwner(p, 1);

        Player updated = service.setFavorite(p.id(), card.id());

        assertThat(updated.favoriteCardId()).isEqualTo(card.id());
        assertThat(service.getPlayer(p.id()).favoriteCardId()).isEqualTo(card.id());
    }

    @Test
    void setFavorite_cardNotOwned() {
        Player p = service.createPlayer("kek");
        PokemonCard card = service.createCard("Pikachu", "ELECTRIC", "COMMON", "art");

        assertThatThrownBy(() -> service.setFavorite(p.id(), card.id()))
                .isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_OWNED");
        assertThat(service.getPlayer(p.id()).favoriteCardId()).isNull();
    }

    @Test
    void setFavorite_unknownCard() {
        Player p = service.createPlayer("kek");
        assertThatThrownBy(() -> service.setFavorite(p.id(), 999)).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_FOUND");
    }

    @Test
    void setFavorite_unknownPlayer() {
        assertThatThrownBy(() -> service.setFavorite(999, 1)).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
    }

    @Test
    void clearFavorite_removesLink() {
        Player p = service.createPlayer("lol");
        PokemonCard card = singleCardWithOwner(p, 1);
        service.setFavorite(p.id(), card.id());
        assertThat(service.clearFavorite(p.id()).favoriteCardId()).isNull();
    }

    @Test
    void deleteCard_favoriteOfPlayerIsProtected() {
        Player p = service.createPlayer("lol");
        PokemonCard card = singleCardWithOwner(p, 1);
        service.setFavorite(p.id(), card.id());

        assertThatThrownBy(() -> service.deleteCard(card.id()))
                .isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_IN_COLLECTION");
    }

    @Test
    void transfer_movesOneCopy() {
        Player from = service.createPlayer("kek");
        Player to = service.createPlayer("lol");
        PokemonCard card = singleCardWithOwner(from, 2);
        TransferResult result = service.transferCard(from.id(), to.id(), card.id());
        assertThat(result.fromQuantity()).isEqualTo(1);
        assertThat(result.toQuantity()).isEqualTo(1);
        assertThat(service.getPlayer(from.id()).collection()).containsEntry(card.id(), 1);
        assertThat(service.getPlayer(to.id()).collection()).containsEntry(card.id(), 1);
    }

    @Test
    void transfer_lastCopyRemovesCardAndResetsFavorite() {
        Player from = service.createPlayer("lol");
        Player to = service.createPlayer("kek");
        PokemonCard card = singleCardWithOwner(from, 1);
        service.setFavorite(from.id(), card.id());
        service.transferCard(from.id(), to.id(), card.id());
        Player after = service.getPlayer(from.id());
        assertThat(after.collection()).doesNotContainKey(card.id());
        assertThat(after.favoriteCardId()).isNull();
    }

    @Test
    void transfer_keepsFavoriteWhileCopiesRemain() {
        Player from = service.createPlayer("lol");
        Player to = service.createPlayer("kek");
        PokemonCard card = singleCardWithOwner(from, 2);
        service.setFavorite(from.id(), card.id());

        service.transferCard(from.id(), to.id(), card.id());

        assertThat(service.getPlayer(from.id()).favoriteCardId()).isEqualTo(card.id());
    }

    @Test
    void transfer_cardNotOwned_changesNothing() {
        Player from = service.createPlayer("lol");
        Player to = service.createPlayer("kek");
        PokemonCard card = service.createCard("Pikachu", "ELECTRIC", "COMMON", "art");
        assertThatThrownBy(() -> service.transferCard(from.id(), to.id(), card.id())).isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_OWNED");
        assertThat(service.getPlayer(to.id()).collection()).isEmpty();
    }

    @Test
    void transfer_toSamePlayer() {
        Player p = service.createPlayer("lol");
        PokemonCard card = singleCardWithOwner(p, 1);
        assertThatThrownBy(() -> service.transferCard(p.id(), p.id(), card.id())).isInstanceOf(ValidationException.class).hasFieldOrPropertyWithValue("code", "SAME_PLAYER");
    }

    @Test
    void transfer_unknownRecipient() {
        Player from = service.createPlayer("loll");
        PokemonCard card = singleCardWithOwner(from, 1);
        assertThatThrownBy(() -> service.transferCard(from.id(), 999, card.id())).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
        assertThat(service.getPlayer(from.id()).collection()).containsEntry(card.id(), 1);
    }

    @Test
    void transfer_unknownCard() {
        Player from = service.createPlayer("kek");
        Player to = service.createPlayer("lol");
        assertThatThrownBy(() -> service.transferCard(from.id(), to.id(), 999)).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_FOUND");
    }

    @Test
    void listPlayerDetails_containsFavoriteAndCollection() {
        Player p = service.createPlayer("lol");
        PokemonCard card = singleCardWithOwner(p, 3);
        service.setFavorite(p.id(), card.id());
        List<PlayerDetails> list = service.listPlayerDetails(null);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).favoriteCard().name()).isEqualTo("Pikachu");
        assertThat(list.get(0).cards()).hasSize(1);
        assertThat(list.get(0).cards().get(0).quantity()).isEqualTo(3);
    }

    @Test
    void listPlayerDetails_filterByName() {
        service.createPlayer("kek");
        service.createPlayer("lol");
        assertThat(service.listPlayerDetails("lo")).extracting(PlayerDetails::name).containsExactly("lol");
    }

    @Test
    void listPlayerDetails_loadsCardsInOneBatchNotPerPlayer() {
        service.createCard("Pikachu", "ELECTRIC", "COMMON", "art");
        service.createCard("Bulbasaur", "GRASS", "COMMON", "art");
        for (int i = 0; i < 40; i++) {
            Player p = service.createPlayer("player" + i);
            service.draw(p.id());
        }
        cardRepo.findByIdCalls = 0;
        cardRepo.findAllByIdsCalls = 0;
        playerRepo.findAllCalls = 0;
        List<PlayerDetails> list = service.listPlayerDetails(null);
        assertThat(list).hasSize(40);
        assertThat(playerRepo.findAllCalls).isEqualTo(1);
        assertThat(cardRepo.findAllByIdsCalls).isEqualTo(1);
        assertThat(cardRepo.findByIdCalls).isZero();
    }

    @Test
    void getPlayerDetails_unknownPlayer() {
        assertThatThrownBy(() -> service.getPlayerDetails(999)).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
    }
}
