package app.service;

import app.domain.*;
import app.domain.exception.ConflictException;
import app.domain.exception.ForbiddenException;
import app.domain.exception.NotFoundException;
import app.repository.InMemoryCardRepository;
import app.repository.InMemoryPlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
class GameServiceAccessTest {

    private static final Actor ADMIN = new Actor(1, true);
    private static final Actor ALICE = new Actor(2, false);
    private static final Actor BOB = new Actor(3, false);

    private GameService service;
    private InMemoryPlayerRepository playerRepo;
    private Player alicePlayer;
    private Player bobPlayer;
    private PokemonCard card;

    @BeforeEach
    void setUp() {
        playerRepo = new InMemoryPlayerRepository();
        service = new GameService(new InMemoryCardRepository(), playerRepo, new Random(1));
        card = service.createCard(ADMIN, "Pikachu", "ELECTRIC", "COMMON", "art");
        alicePlayer = service.createPlayer(ALICE, "ash");
        bobPlayer = service.createPlayer(BOB, "gary");
        service.draw(ALICE, alicePlayer.id());
    }

    private void assertForbidden(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOf(ForbiddenException.class).hasFieldOrPropertyWithValue("code", code);
    }

    @Test
    void createdPlayerBelongsToCreator() {
        assertThat(alicePlayer.ownerId()).isEqualTo(ALICE.userId());
        assertThat(bobPlayer.ownerId()).isEqualTo(BOB.userId());
    }


    @Test
    void userCannotCreateCard_catalogUnchanged() {
        assertForbidden(() -> service.createCard(ALICE, "Mew", "PSYCHIC", "LEGENDARY", "art"), "ADMIN_ONLY");
        assertThat(service.listCards(null, null)).hasSize(1);
    }

    @Test
    void userCannotUpdateCard_cardUnchanged() {
        assertForbidden(() -> service.updateCard(ALICE, card.id(), "Hacked", "FIRE", "COMMON", "x"), "ADMIN_ONLY");
        assertThat(service.getCard(card.id())).isEqualTo(card);
    }

    @Test
    void userCannotDeleteCard_cardStays() {
        PokemonCard spare = service.createCard(ADMIN, "Psyduck", "WATER", "COMMON", "art");
        assertForbidden(() -> service.deleteCard(ALICE, spare.id()), "ADMIN_ONLY");
        assertThat(service.getCard(spare.id())).isEqualTo(spare);
    }

    @Test
    void adminCanManageCatalog() {
        PokemonCard c = service.createCard(ADMIN, "Psyduck", "WATER", "COMMON", "art");
        service.updateCard(ADMIN, c.id(), "Psyduck2", "WATER", "COMMON", "art");
        service.deleteCard(ADMIN, c.id());
        assertThat(service.listCards(null, null)).hasSize(1);
    }

    @Test
    void everyoneCanReadCatalog() {
        assertThat(service.listCards(null, null)).hasSize(1);
        assertThat(service.getCard(card.id())).isEqualTo(card);
    }


    @Test
    void userCanReadOwnPlayerAndCollection() {
        assertThat(service.getPlayer(ALICE, alicePlayer.id()).collection()).containsEntry(card.id(), 1);
        assertThat(service.collection(ALICE, alicePlayer.id()).cards()).hasSize(1);
    }

    @Test
    void userCannotReadForeignPlayerOrCollection() {
        assertForbidden(() -> service.getPlayer(BOB, alicePlayer.id()), "NOT_OWNER");
        assertForbidden(() -> service.collection(BOB, alicePlayer.id()), "NOT_OWNER");
        assertForbidden(() -> service.getPlayerDetails(BOB, alicePlayer.id()), "NOT_OWNER");
    }

    @Test
    void adminCanReadAnyPlayer() {
        assertThat(service.getPlayer(ADMIN, alicePlayer.id()).name()).isEqualTo("ash");
        assertThat(service.collection(ADMIN, alicePlayer.id()).cards()).hasSize(1);
    }

    @Test
    void publicPlayerListShowsEveryoneWithoutCollections() {
        List<PlayerSummary> list = service.listPlayers(BOB, null);

        assertThat(list).extracting(PlayerSummary::name).containsExactlyInAnyOrder("ash", "gary");
        assertThat(list).extracting(PlayerSummary::ownerId)
                .containsExactlyInAnyOrder(ALICE.userId(), BOB.userId());
    }

    @Test
    void detailedListContainsOnlyOwnPlayersForUser() {
        assertThat(service.listPlayerDetails(BOB, null)).extracting(PlayerDetails::name).containsExactly("gary");
        assertThat(service.listPlayerDetails(ALICE, null)).extracting(PlayerDetails::name).containsExactly("ash");
    }

    @Test
    void detailedListContainsEveryoneForAdmin() {
        assertThat(service.listPlayerDetails(ADMIN, null)).hasSize(2);
    }


    @Test
    void userCannotRenameForeignPlayer_nameUnchanged() {
        assertForbidden(() -> service.updatePlayer(BOB, alicePlayer.id(), "stolen"), "NOT_OWNER");
        assertThat(service.getPlayer(ALICE, alicePlayer.id()).name()).isEqualTo("ash");
    }

    @Test
    void userCannotDeleteForeignPlayer_playerStays() {
        assertForbidden(() -> service.deletePlayer(BOB, alicePlayer.id()), "NOT_OWNER");
        assertThat(service.getPlayer(ALICE, alicePlayer.id()).id()).isEqualTo(alicePlayer.id());
    }

    @Test
    void adminCanRenameAndDeleteAnyPlayer() {
        service.updatePlayer(ADMIN, alicePlayer.id(), "renamed");
        assertThat(service.getPlayer(ADMIN, alicePlayer.id()).name()).isEqualTo("renamed");
        service.deletePlayer(ADMIN, alicePlayer.id());
        assertThatThrownBy(() -> service.getPlayer(ADMIN, alicePlayer.id())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void userCannotDrawForForeignPlayer_collectionUnchanged() {
        assertForbidden(() -> service.draw(BOB, alicePlayer.id()), "NOT_OWNER");
        assertThat(service.getPlayer(ALICE, alicePlayer.id()).collection()).containsEntry(card.id(), 1);
    }

    @Test
    void adminCannotPlayForSomeoneElse() {
        assertForbidden(() -> service.draw(ADMIN, alicePlayer.id()), "NOT_OWNER");
    }

    @Test
    void userCannotChangeFavoriteOfForeignPlayer() {
        assertForbidden(() -> service.setFavorite(BOB, alicePlayer.id(), card.id()), "NOT_OWNER");
        assertForbidden(() -> service.clearFavorite(BOB, alicePlayer.id()), "NOT_OWNER");
        assertThat(service.getPlayer(ALICE, alicePlayer.id()).favoriteCardId()).isNull();
    }


    @Test
    void userCanTransferOwnCardToForeignPlayer() {
        TransferResult result = service.transferCard(ALICE, alicePlayer.id(), bobPlayer.id(), card.id());

        assertThat(result.toQuantity()).isEqualTo(1);
        assertThat(service.getPlayer(BOB, bobPlayer.id()).collection()).containsEntry(card.id(), 1);
        assertThat(service.getPlayer(ALICE, alicePlayer.id()).collection()).doesNotContainKey(card.id());
    }

    @Test
    void userCannotTransferFromForeignPlayer_nothingChanges() {
        assertForbidden(() -> service.transferCard(BOB, alicePlayer.id(), bobPlayer.id(), card.id()), "NOT_OWNER");

        assertThat(service.getPlayer(ALICE, alicePlayer.id()).collection()).containsEntry(card.id(), 1);
        assertThat(service.getPlayer(BOB, bobPlayer.id()).collection()).isEmpty();
    }

    @Test
    void adminCannotTransferFromSomeoneElsesPlayer() {
        assertForbidden(() -> service.transferCard(ADMIN, alicePlayer.id(), bobPlayer.id(), card.id()), "NOT_OWNER");
    }

    @Test
    void forbiddenTransferDoesNotWriteAnything() {
        int savesBefore = playerRepo.saveCalls;
        assertForbidden(() -> service.transferCard(BOB, alicePlayer.id(), bobPlayer.id(), card.id()), "NOT_OWNER");
        assertThat(playerRepo.saveCalls).isEqualTo(savesBefore);
    }

    @Test
    void transferToMissingPlayerIsNotFoundNotForbidden() {
        assertThatThrownBy(() -> service.transferCard(ALICE, alicePlayer.id(), 999, card.id())).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
    }

    @Test
    void notOwnedCardStillConflictForOwner() {
        assertThatThrownBy(() -> service.transferCard(BOB, bobPlayer.id(), alicePlayer.id(), card.id())).isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "CARD_NOT_OWNED");
    }
}
