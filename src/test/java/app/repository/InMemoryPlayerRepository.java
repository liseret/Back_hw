package app.repository;

import app.domain.PlayerState;

import java.util.*;

public class InMemoryPlayerRepository implements PlayerRepository {
    private final Map<Integer, PlayerState> players = new LinkedHashMap<>();
    private int nextId = 1;

    public int findAllCalls;
    public int saveCalls;

    @Override
    public PlayerState save(PlayerState p) {
        saveCalls++;
        PlayerState stored;
        if (p.getId() == 0) {
            stored = new PlayerState(nextId++, p.getOwnerId(), p.getName(), p.getLegendaryPulls(), p.getFavoriteCardId(), p.getCollection());
        } else {
            stored = p;
        }

        players.put(stored.getId(), stored);
        return stored;
    }
    @Override
    public Optional<PlayerState> findById(int id) {
        return Optional.ofNullable(players.get(id));
    }
    @Override
    public Optional<PlayerState> findByIdForUpdate(int id) {
        return findById(id);
    }
    @Override
    public List<PlayerState> findAllByOwnerId(int ownerId) {
        findAllCalls++;
        return players.values().stream().filter(p -> p.getOwnerId() == ownerId).toList();
    }
    @Override
    public List<PlayerState> findAll() {
        findAllCalls++;
        return new ArrayList<>(players.values());
    }
    @Override
    public void delete(int id) {
        players.remove(id);
    }
    @Override
    public boolean existsByName(String n) {
        return players.values().stream().anyMatch(p -> p.getName().equalsIgnoreCase(n));
    }
    @Override
    public boolean existsByNameExcept(String n, int id) {
        return players.values().stream().anyMatch(p -> p.getId() != id && p.getName().equalsIgnoreCase(n));
    }
    @Override
    public boolean isCardUsed(int cardId) {
        return players.values().stream().anyMatch(p ->
                p.getCollection().getOrDefault(cardId, 0) > 0 || Integer.valueOf(cardId).equals(p.getFavoriteCardId()));
    }
}
