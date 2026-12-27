package app.domain;

import java.util.List;

public record PlayerDetails(int id, int ownerId, String name, int legendaryPulls, PokemonCard favoriteCard, List<CollectionEntry> cards) {
}
