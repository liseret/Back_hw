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
    public PlayerState save(PlayerState s) {
        boolean isNew = s.getId() == 0;
        PlayerEntity e;
        if (isNew) {
            e = PlayerEntity.create();
        }
        else {
            e = players.findWithCollectionById(s.getId())
                    .orElseThrow(() -> new IllegalStateException("Игрок " + s.getId() + " не найден"));
        }

        e.setOwnerId(s.getOwnerId());
        e.setName(s.getName());
        e.setLegendaryPulls(s.getLegendaryPulls());
        e.setFavoriteCard(s.getFavoriteCardId() == null ? null : cards.getReferenceById(s.getFavoriteCardId()));
        syncEntries(e, s.getCollection());
        if (isNew) players.save(e);
        players.flush();
        return toDomain(e);
    }
    @Override
    public Optional<PlayerState> findById(int id) {
        return players.findWithCollectionById(id).map(JpaPlayerRepository::toDomain);
    }

    @Override
    public Optional<PlayerState> findByIdForUpdate(int id) {
        if (players.lockRow(id).isEmpty()) {
            return Optional.empty();
        }
        return findById(id);
    }

    @Override
    public List<PlayerState> findAllByOwnerId(int ownerId) {
        return players.findAllWithCollectionByOwner(ownerId).stream().map(JpaPlayerRepository::toDomain).toList();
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
        return players.isCardInAnyCollection(cardId) || players.isCardFavoriteOfAnyone(cardId);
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
        e.getEntries().stream()
                .sorted(Comparator.comparing(PlayerCardEntity::getId))
                .forEach(pe -> collection.put(pe.getCard().getId(), pe.getQuantity()));
        Integer favorite = e.getFavoriteCard() == null ? null : e.getFavoriteCard().getId();
        return new PlayerState(e.getId(), e.getOwnerId(), e.getName(), e.getLegendaryPulls(), favorite, collection);
    }
}
