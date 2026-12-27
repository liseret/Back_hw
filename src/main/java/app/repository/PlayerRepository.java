package app.repository;

import app.domain.PlayerState;

import java.util.List;
import java.util.Optional;

public interface PlayerRepository {
    PlayerState save(PlayerState player);
    Optional<PlayerState> findById(int id);
    Optional<PlayerState> findByIdForUpdate(int id);
    List<PlayerState> findAllByOwnerId(int ownerId);
    List<PlayerState> findAll();
    void delete(int id);
    boolean existsByName(String name);
    boolean existsByNameExcept(String name, int id);
    boolean isCardUsed(int cardId);
}
