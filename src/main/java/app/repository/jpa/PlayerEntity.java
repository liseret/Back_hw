package app.repository.jpa;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "players")
public class PlayerEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "owner_id", nullable = false)
    private int ownerId;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(name = "legendary_pulls", nullable = false)
    private int legendaryPulls;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "favorite_card_id")
    private CardEntity favoriteCard;

    @OneToMany(mappedBy = "player", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PlayerCardEntity> entries = new ArrayList<>();

    protected PlayerEntity() {
    }

    static PlayerEntity create() {
        return new PlayerEntity();
    }

    public Integer getId() {
        return id;
    }
    public int getOwnerId() {
        return ownerId;
    }
    public void setOwnerId(int ownerId) {
        this.ownerId = ownerId;
    }
    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public int getLegendaryPulls() {
        return legendaryPulls;
    }
    public void setLegendaryPulls(int legendaryPulls) {
        this.legendaryPulls = legendaryPulls;
    }
    public CardEntity getFavoriteCard() {
        return favoriteCard;
    }
    public void setFavoriteCard(CardEntity favoriteCard) {
        this.favoriteCard = favoriteCard;
    }
    public List<PlayerCardEntity> getEntries() {
        return entries;
    }
}
