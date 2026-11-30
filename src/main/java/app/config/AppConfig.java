package app.config;
import app.repository.CardRepository;
import app.repository.PlayerRepository;
import app.service.GameService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {
    @Bean
    GameService gameService(CardRepository cardRepo, PlayerRepository playerRepo) {
        return new GameService(cardRepo, playerRepo);
    }
}
