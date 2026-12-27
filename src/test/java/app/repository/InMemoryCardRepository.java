package app.repository;

import app.domain.PokemonCard;

import java.util.*;

public class InMemoryCardRepository implements CardRepository {
    private final Map<Integer, PokemonCard> cards = new LinkedHashMap<>();
    private int nextId = 1;

    public int findByIdCalls;
    public int findAllByIdsCalls;

    @Override
    public PokemonCard save(PokemonCard c) {
        PokemonCard stored;
        if (c.id() == 0) {
            stored = new PokemonCard(nextId++, c.name(), c.type(), c.rarity(), c.art());
        } else {
            stored = c;
        }

        cards.put(stored.id(), stored);
        return stored;
    }
    @Override
    public Optional<PokemonCard> findById(int id) {
        findByIdCalls++;
        return Optional.ofNullable(cards.get(id));
    }
    @Override
    public List<PokemonCard> findAll() {
        return new ArrayList<>(cards.values());
    }
    @Override
    public List<PokemonCard> findAllByIds(Set<Integer> ids) {
        findAllByIdsCalls++;
        return cards.values().stream().filter(c -> ids.contains(c.id())).toList();
    }
    @Override
    public void delete(int id) {
        cards.remove(id);
    }
    @Override
    public int count() {
        return cards.size();
    }
    @Override
    public boolean existsByName(String n) {
        return cards.values().stream().anyMatch(c -> c.name().equalsIgnoreCase(n));
    }
    @Override
    public boolean existsByNameExcept(String n, int id) {
        return cards.values().stream().anyMatch(c -> c.id() != id && c.name().equalsIgnoreCase(n));
    }
    @Override
    public void lockCatalog() {
    }
    @Override
    public boolean legendaryExists() {
        return cards.values().stream().anyMatch(c -> "LEGENDARY".equalsIgnoreCase(c.rarity()));
    }
}
