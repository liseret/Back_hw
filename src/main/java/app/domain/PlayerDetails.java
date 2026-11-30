package app.domain;
import java.util.List;

public record PlayerDetails(int id, String name, int legendaryPulls, PokemonCard favoriteCard, List<CollectionEntry> cards) {
}
