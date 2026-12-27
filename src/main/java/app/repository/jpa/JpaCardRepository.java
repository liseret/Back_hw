package app.repository.jpa;

import app.domain.PokemonCard;
import app.repository.CardRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Component
public class JpaCardRepository implements CardRepository {
    private static final long CATALOG_LOCK_KEY = 4242L;

    private final CardJpaRepository jpa;

    @PersistenceContext
    private EntityManager em;

    public JpaCardRepository(CardJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public PokemonCard save(PokemonCard c) {
        CardEntity e;
        if (c.id() == 0) {
            e = CardEntity.create();
        }
        else {
            e = jpa.findById(c.id())
                    .orElseThrow(() -> new IllegalStateException("Карточка " + c.id() + " не найдена"));
        }

        e.setName(c.name());
        e.setType(c.type());
        e.setRarity(c.rarity());
        e.setArt(c.art());
        return toDomain(jpa.saveAndFlush(e));
    }

    @Override
    public Optional<PokemonCard> findById(int id) {
        return jpa.findById(id).map(JpaCardRepository::toDomain);
    }

    @Override
    public List<PokemonCard> findAll() {
        return jpa.findAllByOrderByIdAsc().stream().map(JpaCardRepository::toDomain).toList();
    }

    @Override
    public List<PokemonCard> findAllByIds(Set<Integer> ids) {
        return jpa.findAllById(ids).stream().map(JpaCardRepository::toDomain).sorted(Comparator.comparingInt(PokemonCard::id)).toList();
    }

    @Override
    public void delete(int id) {
        jpa.deleteById(id);
        jpa.flush();
    }

    @Override
    public int count() {
        return (int) jpa.count();
    }

    @Override
    public boolean existsByName(String name) {
        return jpa.existsByNameIgnoreCase(name);
    }

    @Override
    public boolean existsByNameExcept(String name, int id) {
        return jpa.existsByNameIgnoreCaseAndIdNot(name, id);
    }

    @Override
    public boolean legendaryExists() {
        return jpa.existsByRarity("LEGENDARY");
    }


    @Override
    public void lockCatalog() {
        em.createNativeQuery("select 1 from (select pg_advisory_xact_lock(" + CATALOG_LOCK_KEY + ")) t").getSingleResult();
    }

    static PokemonCard toDomain(CardEntity e) {
        return new PokemonCard(e.getId(), e.getName(), e.getType(), e.getRarity(), e.getArt());
    }
}
