package app.controller;

import app.domain.Player;
import app.domain.UserInfo;
import app.security.AppUserDetails;
import app.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminController {
    private final UserService users;

    public AdminController(UserService users) {
        this.users = users;
    }

    @GetMapping("/users")
    public List<UserInfo> listUsers(@AuthenticationPrincipal AppUserDetails me) {
        return users.listUsers(me.actor()).stream().map(UserInfo::of).toList();
    }

    @GetMapping("/users/{id}")
    public UserInfo getUser(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id) {
        return UserInfo.of(users.getUser(me.actor(), IdParser.parse(id)));
    }

    @PutMapping("/users/{id}/role")
    public UserInfo setRole(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id, @Valid @RequestBody RoleRequest req) {
        return UserInfo.of(users.setRole(me.actor(), IdParser.parse(id), req.role()));
    }

    @DeleteMapping("/users/{id}")
    public Map<String, String> deleteUser(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id) {
        users.deleteUser(me.actor(), IdParser.parse(id));
        return Map.of("message", "Пользователь удалён вместе с его игроками");
    }

    @PutMapping("/players/{id}/owner")
    public Player changeOwner(@AuthenticationPrincipal AppUserDetails me, @PathVariable("id") String id, @Valid @RequestBody OwnerRequest req) {
        return users.changePlayerOwner(me.actor(), IdParser.parse(id), req.userId());
    }

    public record RoleRequest(@NotBlank(message = "role") String role) {}
    public record OwnerRequest(@NotNull(message = "userId") Integer userId) {}
}
