package app.db;

import app.domain.Actor;
import app.domain.User;
import app.service.GameService;
import app.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jpa.properties.hibernate.generate_statistics=true")
abstract class AbstractDbIT {

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresHolder.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", PostgresHolder.POSTGRES::getUsername);
        registry.add("spring.datasource.password", PostgresHolder.POSTGRES::getPassword);
    }

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected GameService service;

    @Autowired
    protected UserService userService;

    @org.springframework.beans.factory.annotation.Value("${local.server.port}")
    protected int port;

    protected Actor admin;
    protected Actor alice;
    protected Actor bob;

    @BeforeEach
    void cleanTables() {
        jdbc.execute("TRUNCATE player_cards, players, cards, users RESTART IDENTITY CASCADE");
        admin = createUser("root", true);
        alice = createUser("alice", false);
        bob = createUser("bob", false);
    }

    protected Actor createUser(String login, boolean asAdmin) {
        User u = userService.register(login, "password1");
        if (asAdmin) jdbc.update("update users set role = 'ADMIN' where id = ?", u.id());
        return new Actor(u.id(), asAdmin);
    }

    protected int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }
}
