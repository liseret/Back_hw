package app.domain;
import java.util.LinkedHashMap;
import java.util.Map;

public class PlayerState {
    private final int id;
    private String name;
    private int legendaryPulls;
    private Integer favoriteCardId;
    private final Map<Integer, Integer> collection = new LinkedHashMap<>();

    public PlayerState(int id, String name) {
        this.id = id; this.name = name;
    }
    public PlayerState(int id, String name, int legendaryPulls, Integer favoriteCardId, Map<Integer, Integer> collection) {
        this.id = id;
        this.name = name;
        this.legendaryPulls = legendaryPulls;
        this.favoriteCardId = favoriteCardId;
        this.collection.putAll(collection);
    }
    public int getId() {

        return id;
    }
    public String getName() {
        return name;
    }
    public void setName(String n) {
        this.name = n;
    }
    public int getLegendaryPulls() {
        return legendaryPulls;
    }
    public void incrementLegendaryPulls() {
        legendaryPulls++;
    }
    public Integer getFavoriteCardId() {
        return favoriteCardId;
    }
    public void setFavoriteCardId(Integer favoriteCardId) {
        this.favoriteCardId = favoriteCardId;
    }
    public Map<Integer, Integer> getCollection() {
        return collection;
    }
    public int addCard(int cardId) {
        return collection.merge(cardId, 1, Integer::sum);
    }
    public int removeCard(int cardId) {
        int left = collection.getOrDefault(cardId, 0) - 1;
        if (left <= 0) {
            collection.remove(cardId);
            return 0;
        }
        collection.put(cardId, left);
        return left;
    }
    public Player snapshot() {
        return new Player(id, name, legendaryPulls, favoriteCardId, new LinkedHashMap<>(collection));
    }
}
