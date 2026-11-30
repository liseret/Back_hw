package app.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PlayerJpaRepository extends JpaRepository<PlayerEntity, Integer> {
    @Query("""
            select distinct p from PlayerEntity p
            left join fetch p.entries e
            left join fetch e.card
            left join fetch p.favoriteCard
            order by p.id
            """)
    List<PlayerEntity> findAllWithCollection();

    @Query("""
            select p from PlayerEntity p
            left join fetch p.entries e
            left join fetch e.card
            left join fetch p.favoriteCard
            where p.id = :id
            """)
    Optional<PlayerEntity> findWithCollectionById(@Param("id") int id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Integer id);

    @Query("select count(e) from PlayerCardEntity e where e.card.id = :cardId")
    long countCardInCollections(@Param("cardId") int cardId);

    @Query("select count(p) from PlayerEntity p where p.favoriteCard.id = :cardId")
    long countCardAsFavorite(@Param("cardId") int cardId);
}
