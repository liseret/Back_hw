ALTER TABLE players ADD COLUMN favorite_card_id INTEGER;

ALTER TABLE players
    ADD CONSTRAINT fk_players_favorite_card
        FOREIGN KEY (favorite_card_id) REFERENCES cards (id) ON DELETE RESTRICT;

UPDATE players p
SET favorite_card_id = (SELECT pc.card_id
                        FROM player_cards pc
                        WHERE pc.player_id = p.id
                        ORDER BY pc.quantity DESC, pc.card_id
                        LIMIT 1);

CREATE INDEX ix_players_favorite_card_id ON players (favorite_card_id);


CREATE UNIQUE INDEX ux_cards_single_legendary ON cards (rarity) WHERE rarity = 'LEGENDARY';
