package app.controller;

import app.ApiException;
import app.domain.*;
import app.security.AppUserDetails;
import app.service.GameService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ApiController {
    private final GameService service;


    public ApiController(GameService service) {
        this.service = service;
    }


    @GetMapping(value = "/cards", produces = MediaType.TEXT_PLAIN_VALUE)
    public String listCards(@RequestParam(value = "rarity",required = false) String rarity,@RequestParam(value = "name",required = false) String name) {
        return renderCards(service.listCards(rarity, name));
    }

    @PostMapping("/cards")
    @ResponseStatus(HttpStatus.CREATED)
    public PokemonCard createCard(@AuthenticationPrincipal AppUserDetails me, @Valid @RequestBody CardRequest req) {
        return service.createCard(me.actor(), req.name(), req.type(), req.rarity(), req.art());
    }

    @GetMapping(value = "/cards/{id}", produces = MediaType.TEXT_PLAIN_VALUE)
    public String getCard(@PathVariable("id") String id) {
        return renderCard(service.getCard(IdParser.parse(id)));
    }

    @PutMapping("/cards/{id}")
    public PokemonCard updateCard(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id, @Valid @RequestBody CardRequest req) {
        return service.updateCard(me.actor(), IdParser.parse(id), req.name(), req.type(), req.rarity(), req.art());
    }

    @DeleteMapping("/cards/{id}")
    public Map<String, String> deleteCard(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id) {
        service.deleteCard(me.actor(), IdParser.parse(id));
        return Map.of("message", "Карточка удалена");
    }

    @GetMapping("/players")
    public Object listPlayers(@AuthenticationPrincipal AppUserDetails me, @RequestParam(value = "name",required = false) String name,
                              @RequestParam(value = "include",required = false) String include) {
        if (include == null) return service.listPlayers(me.actor(), name);
        checkInclude(include);
        return service.listPlayerDetails(me.actor(), name);
    }

    @PostMapping("/players")
    @ResponseStatus(HttpStatus.CREATED)
    public Player createPlayer(@AuthenticationPrincipal AppUserDetails me, @Valid @RequestBody PlayerRequest req) {
        return service.createPlayer(me.actor(), req.name());
    }

    @GetMapping("/players/{id}")
    public Object getPlayer(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id, @RequestParam(value = "include",required = false) String include) {
        int playerId = IdParser.parse(id);
        if (include == null) return service.getPlayer(me.actor(), playerId);
        checkInclude(include);
        return service.getPlayerDetails(me.actor(), playerId);
    }

    @PutMapping("/players/{id}")
    public Player updatePlayer(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id, @Valid @RequestBody PlayerRequest req) {
        return service.updatePlayer(me.actor(), IdParser.parse(id), req.name());
    }
    @DeleteMapping("/players/{id}")
    public Map<String, String> deletePlayer(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id) {
        service.deletePlayer(me.actor(), IdParser.parse(id));
        return Map.of("message", "Игрок удалён");
    }
    @GetMapping("/players/{id}/cards")
    public Collection collection(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id) {
        return service.collection(me.actor(), IdParser.parse(id));
    }

    @PostMapping("/players/{id}/draw")
    public DrawResult draw(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id) {
        return service.draw(me.actor(), IdParser.parse(id));
    }

    @PutMapping("/players/{id}/favorite")
    public Player setFavorite(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id, @Valid @RequestBody FavoriteRequest req) {
        return service.setFavorite(me.actor(), IdParser.parse(id), req.cardId());
    }

    @DeleteMapping("/players/{id}/favorite")
    public Player clearFavorite(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id) {
        return service.clearFavorite(me.actor(), IdParser.parse(id));
    }


    @PostMapping("/players/{id}/transfer")
    public TransferResult transfer(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id, @Valid @RequestBody TransferRequest req) {
        return service.transferCard(me.actor(), IdParser.parse(id), req.toPlayerId(), req.cardId());
    }

    public record CardRequest(
            @NotBlank(message = "name") String name,
            @NotBlank(message = "type") String type,
            @NotBlank(message = "rarity") String rarity,
            @NotBlank(message = "art") String art) {}
    public record PlayerRequest(@NotBlank(message = "name") String name) {}
    public record FavoriteRequest(@NotNull(message = "cardId") Integer cardId) {}
    public record TransferRequest(
            @NotNull(message = "toPlayerId") Integer toPlayerId,
            @NotNull(message = "cardId") Integer cardId) {}

    private void checkInclude(String include) {
        if (!"cards".equals(include))
            throw new ApiException(400, "INVALID_INCLUDE", "Параметр include поддерживает только значение cards");
    }

    private String renderCards(List<PokemonCard> cards) {
        if (cards.isEmpty()) return "Карточки не найдены.\n";
        StringBuilder sb = new StringBuilder();
        for (PokemonCard c : cards) sb.append(renderCard(c)).append("\n\n");
        return sb.toString();
    }
    private String renderCard(PokemonCard c) {
        StringBuilder sb = new StringBuilder();
        sb.append("================================\n");
        sb.append("           ").append(c.name()).append("\n");
        sb.append("================================\n");
        sb.append("ID: ").append(c.id()).append("\n");
        sb.append("TYPE: ").append(c.type()).append("\n");
        sb.append("RARITY: ").append(c.rarity()).append("\n");
        sb.append("--------------------------------\n");
        sb.append(c.art());
        if (!c.art().endsWith("\n")) sb.append("\n");
        sb.append("================================\n");
        return sb.toString();
    }
}
