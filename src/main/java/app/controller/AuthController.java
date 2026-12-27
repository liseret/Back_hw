package app.controller;

import app.domain.UserInfo;
import app.security.AppUserDetails;
import app.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
public class AuthController {
    private final UserService users;

    public AuthController(UserService users) {
        this.users = users;
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserInfo register(@Valid @RequestBody RegisterRequest req) {
        return UserInfo.of(users.register(req.login(), req.password()));
    }

    @GetMapping("/auth/me")
    public UserInfo me(@AuthenticationPrincipal AppUserDetails me) {
        return UserInfo.of(users.getUser(me.actor(), me.id()));
    }

    public record RegisterRequest(
            @NotBlank(message = "login") String login,
            @NotBlank(message = "password") String password) {}
}
