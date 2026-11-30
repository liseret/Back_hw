package app.repository.jpa;

import app.domain.PokemonCard;
import app.repository.CardRepository;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Component
public class JpaCardRepository implements CardRepository {
    private final CardJpaRepository jpa;

    public JpaCardRepository(CardJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public PokemonCard save(PokemonCard card) {
        CardEntity cardEntity;
        if (card.id() == 0) {
            cardEntity = CardEntity.create();
        }
        else {
            cardEntity = jpa.findById(card.id()).orElseThrow(() -> new IllegalStateException("Карточка " + card.id() + " не найдена"));
        }
        cardEntity.setName(card.name());
        cardEntity.setType(card.type());
        cardEntity.setRarity(card.rarity());
        cardEntity.setArt(card.art());
        CardEntity savedCard = jpa.saveAndFlush(cardEntity);
        return toDomain(savedCard);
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

    static PokemonCard toDomain(CardEntity e) {
        return new PokemonCard(e.getId(), e.getName(), e.getType(), e.getRarity(), e.getArt());
    }
}
