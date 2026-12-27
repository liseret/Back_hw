package app.repository;

import app.domain.PokemonCard;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CardRepository {
    PokemonCard save(PokemonCard card);
    Optional<PokemonCard> findById(int id);
    List<PokemonCard> findAll();
    List<PokemonCard> findAllByIds(Set<Integer> ids);
    void delete(int id);
    int count();
    boolean existsByName(String name);
    boolean existsByNameExcept(String name, int id);
    boolean legendaryExists();
    void lockCatalog();
}
