package app.domain;

import java.util.Map;

public record Player(int id, int ownerId, String name, int legendaryPulls, Integer favoriteCardId, Map<Integer, Integer> collection) {
}
