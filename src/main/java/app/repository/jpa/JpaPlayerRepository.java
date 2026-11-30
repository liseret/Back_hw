package app.repository.jpa;

import app.domain.PlayerState;
import app.repository.PlayerRepository;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class JpaPlayerRepository implements PlayerRepository {
    private final PlayerJpaRepository players;
    private final CardJpaRepository cards;

    public JpaPlayerRepository(PlayerJpaRepository players, CardJpaRepository cards) {
        this.players = players;
        this.cards = cards;
    }

    @Override
    public PlayerState save(PlayerState player) {
        boolean isNewPlayer = player.getId() == 0;
        PlayerEntity playerEntity;
        if (isNewPlayer) {
            playerEntity = PlayerEntity.create();
        }
        else {
            playerEntity = players.findWithCollectionById(player.getId()).orElseThrow(() -> new IllegalStateException("Игрок " + player.getId() + " не найден"));
        }
        playerEntity.setName(player.getName());
        playerEntity.setLegendaryPulls(player.getLegendaryPulls());

        if (player.getFavoriteCardId() == null) {
            playerEntity.setFavoriteCard(null);
        }
        else {
            playerEntity.setFavoriteCard(
                    cards.getReferenceById(player.getFavoriteCardId()));
        }
        syncEntries(playerEntity, player.getCollection());
        if (isNewPlayer) {
            players.save(playerEntity);
        }
        players.flush();
        return toDomain(playerEntity);
    }

    @Override
    public Optional<PlayerState> findById(int id) {
        return players.findWithCollectionById(id).map(JpaPlayerRepository::toDomain);
    }

    @Override
    public List<PlayerState> findAll() {
        return players.findAllWithCollection().stream().map(JpaPlayerRepository::toDomain).toList();
    }

    @Override
    public void delete(int id) {
        players.deleteById(id);
        players.flush();
    }

    @Override
    public boolean existsByName(String name) {
        return players.existsByNameIgnoreCase(name);
    }

    @Override
    public boolean existsByNameExcept(String name, int id) {
        return players.existsByNameIgnoreCaseAndIdNot(name, id);
    }

    @Override
    public boolean isCardUsed(int cardId) {
        return players.countCardInCollections(cardId) > 0 || players.countCardAsFavorite(cardId) > 0;
    }

    private void syncEntries(PlayerEntity e, Map<Integer, Integer> wanted) {
        Map<Integer, PlayerCardEntity> existing = new HashMap<>();
        for (PlayerCardEntity pe : e.getEntries()) existing.put(pe.getCard().getId(), pe);

        e.getEntries().removeIf(pe -> !wanted.containsKey(pe.getCard().getId()));
        for (Map.Entry<Integer, Integer> w : wanted.entrySet()) {
            PlayerCardEntity pe = existing.get(w.getKey());
            if (pe == null) {
                pe = PlayerCardEntity.create();
                pe.setPlayer(e);
                pe.setCard(cards.getReferenceById(w.getKey()));
                e.getEntries().add(pe);
            }
            pe.setQuantity(w.getValue());
        }
    }

    static PlayerState toDomain(PlayerEntity e) {
        Map<Integer, Integer> collection = new LinkedHashMap<>();
        e.getEntries().stream().sorted(Comparator.comparing(PlayerCardEntity::getId)).forEach(pe -> collection.put(pe.getCard().getId(), pe.getQuantity()));
        Integer favorite = e.getFavoriteCard() == null ? null : e.getFavoriteCard().getId();
        return new PlayerState(e.getId(), e.getName(), e.getLegendaryPulls(), favorite, collection);
    }
}
