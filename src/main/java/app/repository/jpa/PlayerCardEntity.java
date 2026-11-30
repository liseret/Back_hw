package app.repository.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "player_cards")
public class PlayerCardEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private PlayerEntity player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "card_id", nullable = false)
    private CardEntity card;

    @Column(nullable = false)
    private int quantity;

    protected PlayerCardEntity() {
    }

    static PlayerCardEntity create() {
        return new PlayerCardEntity();
    }

    public Integer getId() {
        return id;
    }
    public PlayerEntity getPlayer() {
        return player;
    }
    public void setPlayer(PlayerEntity player) {
        this.player = player;
    }
    public CardEntity getCard() {
        return card;
    }
    public void setCard(CardEntity card) {
        this.card = card;
    }
    public int getQuantity() {
        return quantity;
    }
    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }
}
