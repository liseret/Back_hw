package app.config;

import app.domain.User;
import app.repository.CardRepository;
import app.repository.PlayerRepository;
import app.repository.UserRepository;
import app.service.GameService;
import app.service.PasswordHasher;
import app.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {
    @Bean
    GameService gameService(CardRepository cardRepo, PlayerRepository playerRepo) {
        return new GameService(cardRepo, playerRepo);
    }

    @Bean
    UserService userService(UserRepository userRepo, PlayerRepository playerRepo, PasswordHasher hasher) {
        return new UserService(userRepo, playerRepo, hasher);
    }

    @Bean
    ApplicationRunner adminBootstrap(UserRepository users, PasswordHasher hasher, @Value("${app.admin.password}") String adminPassword) {
        return args -> users.findByLogin("admin").filter(u -> "!".equals(u.passwordHash())).ifPresent(u -> users.save(new User(u.id(), u.login(), hasher.hash(adminPassword), u.role())));
    }
}
