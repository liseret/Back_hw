package app.service;

import app.domain.*;
import app.domain.Collection;
import app.domain.exception.ConflictException;
import app.domain.exception.ForbiddenException;
import app.domain.exception.NotFoundException;
import app.domain.exception.ValidationException;
import app.repository.CardRepository;
import app.repository.PlayerRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Transactional
public class GameService {
    public static final String COMMON = "COMMON";
    public static final String LEGENDARY = "LEGENDARY";
    private static final int MAX_CARDS = 5;
    private static final int MAX_NAME = 50;
    private static final int MAX_TYPE = 30;
    private static final int MAX_ART = 1000;

    private final CardRepository cards;
    private final PlayerRepository players;
    private final Random random;

    public GameService(CardRepository cards, PlayerRepository players) {
        this(cards, players, new Random());
    }

    public GameService(CardRepository cards, PlayerRepository players, Random random) {
        this.cards = cards;
        this.players = players;
        this.random = random;
    }

    @Transactional(readOnly = true)
    public List<PokemonCard> listCards(String rarity, String name) {
        return cards.findAll().stream().filter(c -> rarity == null || c.rarity().equalsIgnoreCase(rarity)).filter(c -> name == null || c.name().toLowerCase().contains(name.toLowerCase())).toList();
    }
    @Transactional(readOnly = true)
    public PokemonCard getCard(int id) {
        return findCard(id);
    }

    public PokemonCard createCard(Actor actor, String name, String type, String rarity, String art) {
        requireAdmin(actor);
        name=name.trim();
        type=type.trim();
        rarity=rarity.trim();
        validateCard(name, type, rarity, art);
        cards.lockCatalog();
        String r = rarity.toUpperCase();
        if (r.equals(LEGENDARY) && cards.legendaryExists())
            throw new ConflictException("LEGENDARY_LIMIT", "В каталоге уже есть LEGENDARY-карточка, вторую создать нельзя");
        if (cards.existsByName(name))
            throw new ConflictException("DUPLICATE_CARD", "Карточка с таким названием уже существует");
        if (cards.count() >= MAX_CARDS)
            throw new ConflictException("CARD_LIMIT", "В каталоге может быть максимум " + MAX_CARDS + " карточек");
        return cards.save(new PokemonCard(0, name, type, r, art));
    }

    public PokemonCard updateCard(Actor actor, int id, String name, String type, String rarity, String art) {
        requireAdmin(actor);
        cards.lockCatalog();
        PokemonCard old = findCard(id);
        name=name.trim();
        type=type.trim();
        rarity=rarity.trim();
        validateCard(name, type, rarity, art);
        String r = rarity.toUpperCase();
        if (old.rarity().equals(LEGENDARY) && !r.equals(LEGENDARY))
            throw new ConflictException("LEGENDARY_PROTECTED", "Редкость LEGENDARY-карточки изменить нельзя");
        if (!old.rarity().equals(LEGENDARY) && r.equals(LEGENDARY) && cards.legendaryExists())
            throw new ConflictException("LEGENDARY_LIMIT", "В каталоге уже есть LEGENDARY-карточка, вторую создать нельзя");
        if (cards.existsByNameExcept(name, id))
            throw new ConflictException("DUPLICATE_CARD", "Карточка с таким названием уже существует");
        return cards.save(new PokemonCard(id, name, type, r, art));
    }

    public void deleteCard(Actor actor, int id) {
        requireAdmin(actor);
        cards.lockCatalog();
        PokemonCard c = findCard(id);
        if (c.rarity().equals(LEGENDARY))
            throw new ConflictException("LEGENDARY_PROTECTED", "LEGENDARY-карточку нельзя удалить из каталога");
        if (players.isCardUsed(id))
            throw new ConflictException("CARD_IN_COLLECTION", "Нельзя удалить карточку, которая есть у игроков");
        cards.delete(id);
    }


    @Transactional(readOnly = true)
    public List<PlayerSummary> listPlayers(Actor actor, String name) {
        return filterByName(players.findAll(), name).stream().map(PlayerState::summary).toList();
    }
    @Transactional(readOnly = true)
    public Player getPlayer(Actor actor, int id) {
        PlayerState p = findPlayer(id);
        requireOwnerOrAdmin(actor, p);
        return p.snapshot();
    }


    @Transactional(readOnly = true)
    public List<PlayerDetails> listPlayerDetails(Actor actor, String name) {
        List<PlayerState> source = actor.admin() ? players.findAll() : players.findAllByOwnerId(actor.userId());
        return toDetails(filterByName(source, name));
    }
    @Transactional(readOnly = true)
    public PlayerDetails getPlayerDetails(Actor actor, int id) {
        PlayerState p = findPlayer(id);
        requireOwnerOrAdmin(actor, p);
        return toDetails(List.of(p)).get(0);
    }

    @Transactional(readOnly = true)
    public Collection collection(Actor actor, int playerId) {
        PlayerState p = findPlayer(playerId);
        requireOwnerOrAdmin(actor, p);
        Map<Integer, PokemonCard> byId = loadCards(p.getCollection().keySet());
        List<CollectionEntry> rows = new ArrayList<>();
        for (Map.Entry<Integer, Integer> e : p.getCollection().entrySet()) {
            PokemonCard c = byId.get(e.getKey());
            if (c != null) rows.add(new CollectionEntry(c, e.getValue()));
        }
        return new Collection(p.getId(), p.getName(), p.getLegendaryPulls(), rows);
    }


    public Player createPlayer(Actor actor, String name) {
        name=name.trim();
        validatePlayerName(name);
        if (players.existsByName(name))
            throw new ConflictException("DUPLICATE_PLAYER", "Игрок с таким именем уже существует");
        return players.save(new PlayerState(0, actor.userId(), name)).snapshot();
    }

    public Player updatePlayer(Actor actor, int id, String name) {
        PlayerState playeri = lockPlayer(id);
        requireOwnerOrAdmin(actor, playeri);
        validatePlayerName(name);
        name=name.trim();
        if (players.existsByNameExcept(name, id))
            throw new ConflictException("DUPLICATE_PLAYER", "Игрок с таким именем уже существует");
        playeri.setName(name);
        return players.save(playeri).snapshot();
    }

    public void deletePlayer(Actor actor, int id) {
        PlayerState p = lockPlayer(id);
        requireOwnerOrAdmin(actor, p);
        players.delete(id);
    }

    public DrawResult draw(Actor actor, int playerId) {
        PlayerState p = lockPlayer(playerId);
        requireOwner(actor, p);
        List<PokemonCard> all = cards.findAll();
        if (all.isEmpty()) throw new ConflictException("EMPTY_CATALOG", "В каталоге нет карточек");
        List<PokemonCard> common = all.stream().filter(c -> c.rarity().equals(COMMON)).toList();
        List<PokemonCard> legendary = all.stream().filter(c -> c.rarity().equals(LEGENDARY)).toList();

        PokemonCard picked;
        if (!common.isEmpty() && !legendary.isEmpty()) {
            if (random.nextInt(100) < 80) {
                picked = common.get(random.nextInt(common.size()));
            }
            else {
                picked = legendary.get(random.nextInt(legendary.size()));
            }
        }
        else {
            picked = all.get(random.nextInt(all.size()));
        }

        int owned = p.addCard(picked.id());
        if (picked.rarity().equals(LEGENDARY)) p.incrementLegendaryPulls();
        players.save(p);
        return new DrawResult("Карточка выбита!", picked, owned, p.getLegendaryPulls());
    }

    public Player setFavorite(Actor actor, int playerId, int cardId) {
        PlayerState p = lockPlayer(playerId);
        requireOwner(actor, p);
        findCard(cardId);
        if (p.getCollection().getOrDefault(cardId, 0) <= 0)
            throw new ConflictException("CARD_NOT_OWNED", "У игрока нет этой карточки");
        p.setFavoriteCardId(cardId);
        return players.save(p).snapshot();
    }

    public Player clearFavorite(Actor actor, int playerId) {
        PlayerState p = lockPlayer(playerId);
        requireOwner(actor, p);
        p.setFavoriteCardId(null);
        return players.save(p).snapshot();
    }

    public TransferResult transferCard(Actor actor, int fromId, int toId, int cardId) {
        if (fromId == toId)
            throw new ValidationException("SAME_PLAYER", "Нельзя передать карточку самому себе");


        PlayerState first = players.findByIdForUpdate(Math.min(fromId, toId)).orElse(null);
        PlayerState second = players.findByIdForUpdate(Math.max(fromId, toId)).orElse(null);
        PlayerState from = fromId < toId ? first : second;
        PlayerState to = fromId < toId ? second : first;

        if (from == null) throw playerNotFound();
        requireOwner(actor, from);
        if (to == null) throw playerNotFound();
        PokemonCard card = findCard(cardId);
        if (from.getCollection().getOrDefault(cardId, 0) <= 0)
            throw new ConflictException("CARD_NOT_OWNED", "У игрока нет этой карточки");

        int left = from.removeCard(cardId);
        if (left == 0 && Integer.valueOf(cardId).equals(from.getFavoriteCardId()))
            from.setFavoriteCardId(null);
        int received = to.addCard(cardId);

        players.save(from);
        players.save(to);
        return new TransferResult("Карточка передана", fromId, toId, card, left, received);
    }


    private void requireAdmin(Actor actor) {
        if (!actor.admin())
            throw new ForbiddenException("ADMIN_ONLY", "Операция доступна только администратору");
    }
    private void requireOwnerOrAdmin(Actor actor, PlayerState p) {
        if (!actor.admin() && p.getOwnerId() != actor.userId())
            throw new ForbiddenException("NOT_OWNER", "Этот игрок принадлежит другому пользователю");
    }
    private void requireOwner(Actor actor, PlayerState p) {
        if (p.getOwnerId() != actor.userId())
            throw new ForbiddenException("NOT_OWNER", "Играть за этого игрока может только его владелец");
    }

    private List<PlayerState> filterByName(List<PlayerState> list, String name) {
        return list.stream().filter(p -> name == null || p.getName().toLowerCase().contains(name.toLowerCase())).toList();
    }

    private List<PlayerDetails> toDetails(List<PlayerState> list) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (PlayerState p : list) {
            ids.addAll(p.getCollection().keySet());
            if (p.getFavoriteCardId() != null) ids.add(p.getFavoriteCardId());
        }
        Map<Integer, PokemonCard> byId = loadCards(ids);
        List<PlayerDetails> result = new ArrayList<>();
        for (PlayerState p : list) {
            List<CollectionEntry> rows = new ArrayList<>();
            for (Map.Entry<Integer, Integer> e : p.getCollection().entrySet()) {
                PokemonCard c = byId.get(e.getKey());
                if (c != null) rows.add(new CollectionEntry(c, e.getValue()));
            }
            PokemonCard favorite = p.getFavoriteCardId() == null ? null : byId.get(p.getFavoriteCardId());
            result.add(new PlayerDetails(p.getId(), p.getOwnerId(), p.getName(), p.getLegendaryPulls(), favorite, rows));
        }
        return result;
    }

    private Map<Integer, PokemonCard> loadCards(Set<Integer> ids) {
        Map<Integer, PokemonCard> byId = new HashMap<>();
        if (ids.isEmpty()) return byId;
        for (PokemonCard c : cards.findAllByIds(ids)) byId.put(c.id(), c);
        return byId;
    }

    private void validateCard(String name, String type, String rarity, String art) {
        if (blank(name) || blank(type) || blank(rarity) || blank(art))
            throw new ValidationException("INVALID_CARD", "Поля name, type, rarity и art обязательны");
        if (!rarity.equalsIgnoreCase(COMMON) && !rarity.equalsIgnoreCase(LEGENDARY))
            throw new ValidationException("INVALID_RARITY", "rarity должна быть COMMON или LEGENDARY");
        if (name.length() > MAX_NAME)
            throw new ValidationException("NAME_TOO_LONG", "name не длиннее " + MAX_NAME + " символов");
        if (type.length() > MAX_TYPE)
            throw new ValidationException("TYPE_TOO_LONG", "type не длиннее " + MAX_TYPE + " символов");
        if (art.length() > MAX_ART)
            throw new ValidationException("ART_TOO_LONG", "ASCII-рисунок слишком длинный");
    }
    private void validatePlayerName(String name) {
        if (blank(name))
            throw new ValidationException("INVALID_PLAYER", "Поле name обязательно");
        if (name.length() > MAX_NAME)
            throw new ValidationException("NAME_TOO_LONG", "name не длиннее " + MAX_NAME + " символов");
    }
    private PokemonCard findCard(int id) {
        return cards.findById(id).orElseThrow(() -> new NotFoundException("CARD_NOT_FOUND", "Карточка не найдена"));
    }
    private PlayerState findPlayer(int id) {
        return players.findById(id).orElseThrow(GameService::playerNotFound);
    }
    private PlayerState lockPlayer(int id) {
        return players.findByIdForUpdate(id).orElseThrow(GameService::playerNotFound);
    }
    private static NotFoundException playerNotFound() {
        return new NotFoundException("PLAYER_NOT_FOUND", "Игрок не найден");
    }
    private boolean blank(String v) {
        return v == null || v.trim().isEmpty(); }
}
