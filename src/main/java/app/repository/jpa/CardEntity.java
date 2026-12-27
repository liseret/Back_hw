package app.repository.jpa;

import jakarta.persistence.*;

@Entity
@Table(name = "cards")
public class CardEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(nullable = false, length = 20)
    private String rarity;

    @Column(nullable = false, columnDefinition = "text")
    private String art;

    protected CardEntity() {
    }

    public Integer getId() {
        return id;
    }
    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public String getType() {
        return type;
    }
    public void setType(String type) {
        this.type = type;
    }
    public String getRarity() {
        return rarity;
    }
    public void setRarity(String rarity) {
        this.rarity = rarity;
    }
    public String getArt() {
        return art;
    }
    public void setArt(String art) {
        this.art = art;
    }

    static CardEntity create() {
        return new CardEntity();
    }
}
