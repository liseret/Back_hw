package app.service;

import app.domain.*;
import app.domain.exception.ConflictException;
import app.domain.exception.ForbiddenException;
import app.domain.exception.NotFoundException;
import app.domain.exception.ValidationException;
import app.repository.InMemoryPlayerRepository;
import app.repository.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserServiceTest {

    private InMemoryUserRepository userRepo;
    private InMemoryPlayerRepository playerRepo;
    private UserService service;
    private Actor admin;
    private User adminUser;

    @BeforeEach
    void setUp() {
        userRepo = new InMemoryUserRepository();
        playerRepo = new InMemoryPlayerRepository();
        service = new UserService(userRepo, playerRepo, raw -> "hash:" + raw);
        adminUser = userRepo.save(new User(0, "root", "hash:rootpass", Role.ADMIN));
        admin = Actor.of(adminUser);
    }



    @Test
    void register_createsUserWithRoleUserAndHashedPassword() {
        User u = service.register("alice", "secret1");
        assertThat(u.id()).isPositive();
        assertThat(u.role()).isEqualTo(Role.USER);
        assertThat(u.passwordHash()).isEqualTo("hash:secret1").isNotEqualTo("secret1");
    }

    @Test
    void register_trimsLogin() {
        assertThat(service.register("  alice  ", "secret1").login()).isEqualTo("alice");
    }

    @Test
    void register_duplicateLogin() {
        service.register("alice", "secret1");

        assertThatThrownBy(() -> service.register("alice", "other-pass"))
                .isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "DUPLICATE_LOGIN");
    }

    @Test
    void register_duplicateLoginIgnoresCase() {
        service.register("Alice", "secret1");

        assertThatThrownBy(() -> service.register("aLICE", "secret1")).isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "DUPLICATE_LOGIN");
    }

    @Test
    void register_cannotTakeAdminLogin() {
        assertThatThrownBy(() -> service.register("ROOT", "secret1")).isInstanceOf(ConflictException.class);
    }

    @Test
    void register_badLogin() {
        for (String bad : new String[]{null, "", "ab", "has space", "кириллица", "x".repeat(33)}) {
            assertThatThrownBy(() -> service.register(bad, "secret1")).isInstanceOf(ValidationException.class).hasFieldOrPropertyWithValue("code", "INVALID_LOGIN");
        }
    }

    @Test
    void register_badPassword() {
        for (String bad : new String[]{null, "", "short", "x".repeat(73)}) {
            assertThatThrownBy(() -> service.register("alice", bad)).isInstanceOf(ValidationException.class).hasFieldOrPropertyWithValue("code", "INVALID_PASSWORD");
        }
    }

    @Test
    void register_failureStoresNothing() {
        assertThatThrownBy(() -> service.register("alice", "x")).isInstanceOf(ValidationException.class);

        assertThat(userRepo.existsByLogin("alice")).isFalse();
    }



    @Test
    void user_seesOwnAccount() {
        User alice = service.register("alice", "secret1");

        assertThat(service.getUser(Actor.of(alice), alice.id()).login()).isEqualTo("alice");
    }

    @Test
    void user_cannotSeeForeignAccount() {
        User alice = service.register("alice", "secret1");
        User bob = service.register("bob", "secret1");
        assertThatThrownBy(() -> service.getUser(Actor.of(alice), bob.id())).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void admin_seesAnyAccount() {
        User alice = service.register("alice", "secret1");

        assertThat(service.getUser(admin, alice.id()).login()).isEqualTo("alice");
    }

    @Test
    void admin_listsUsers_userCannot() {
        User alice = service.register("alice", "secret1");
        assertThat(service.listUsers(admin)).hasSize(2);
        assertThatThrownBy(() -> service.listUsers(Actor.of(alice)))
                .isInstanceOf(ForbiddenException.class).hasFieldOrPropertyWithValue("code", "ADMIN_ONLY");
    }



    @Test
    void admin_changesRole() {
        User alice = service.register("alice", "secret1");
        assertThat(service.setRole(admin, alice.id(), "admin").role()).isEqualTo(Role.ADMIN);
        assertThat(userRepo.findById(alice.id()).orElseThrow().role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void user_cannotChangeRoles_includingOwn() {
        User alice = service.register("alice", "secret1");
        assertThatThrownBy(() -> service.setRole(Actor.of(alice), alice.id(), "ADMIN")).isInstanceOf(ForbiddenException.class);
        assertThat(userRepo.findById(alice.id()).orElseThrow().role()).isEqualTo(Role.USER);
    }

    @Test
    void setRole_unknownRole() {
        User alice = service.register("alice", "secret1");

        assertThatThrownBy(() -> service.setRole(admin, alice.id(), "GOD")).isInstanceOf(ValidationException.class).hasFieldOrPropertyWithValue("code", "INVALID_ROLE");
    }

    @Test
    void setRole_unknownUser() {
        assertThatThrownBy(() -> service.setRole(admin, 999, "ADMIN")).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "USER_NOT_FOUND");
    }

    @Test
    void lastAdminCannotBeDemoted() {
        assertThatThrownBy(() -> service.setRole(admin, adminUser.id(), "USER")).isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "LAST_ADMIN");
        assertThat(userRepo.findById(adminUser.id()).orElseThrow().role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void adminCanBeDemotedWhenAnotherAdminExists() {
        User second = service.register("second", "secret1");
        service.setRole(admin, second.id(), "ADMIN");
        assertThat(service.setRole(admin, adminUser.id(), "USER").role()).isEqualTo(Role.USER);
    }



    @Test
    void admin_deletesUser() {
        User alice = service.register("alice", "secret1");
        service.deleteUser(admin, alice.id());
        assertThat(userRepo.findById(alice.id())).isEmpty();
    }

    @Test
    void user_cannotDeleteAnyone_dataStays() {
        User alice = service.register("alice", "secret1");
        User bob = service.register("bob", "secret1");
        assertThatThrownBy(() -> service.deleteUser(Actor.of(alice), bob.id())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.deleteUser(Actor.of(alice), alice.id())).isInstanceOf(ForbiddenException.class);
        assertThat(userRepo.findAll()).hasSize(3);
    }

    @Test
    void admin_cannotDeleteSelf() {
        assertThatThrownBy(() -> service.deleteUser(admin, adminUser.id())).isInstanceOf(ConflictException.class).hasFieldOrPropertyWithValue("code", "SELF_DELETE");
    }

    @Test
    void deleteUser_unknown() {
        assertThatThrownBy(() -> service.deleteUser(admin, 999)).isInstanceOf(NotFoundException.class);
    }



    @Test
    void admin_changesPlayerOwner() {
        User alice = service.register("alice", "secret1");
        PlayerState p = playerRepo.save(new PlayerState(0, adminUser.id(), "legacy"));
        Player updated = service.changePlayerOwner(admin, p.getId(), alice.id());
        assertThat(updated.ownerId()).isEqualTo(alice.id());
    }

    @Test
    void user_cannotChangePlayerOwner() {
        User alice = service.register("alice", "secret1");
        PlayerState p = playerRepo.save(new PlayerState(0, alice.id(), "ash"));
        assertThatThrownBy(() -> service.changePlayerOwner(Actor.of(alice), p.getId(), adminUser.id())).isInstanceOf(ForbiddenException.class);
        assertThat(playerRepo.findById(p.getId()).orElseThrow().getOwnerId()).isEqualTo(alice.id());
    }

    @Test
    void changePlayerOwner_unknownPlayerOrUser() {
        User alice = service.register("alice", "secret1");
        PlayerState p = playerRepo.save(new PlayerState(0, alice.id(), "ash"));

        assertThatThrownBy(() -> service.changePlayerOwner(admin, 999, alice.id())).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "PLAYER_NOT_FOUND");
        assertThatThrownBy(() -> service.changePlayerOwner(admin, p.getId(), 999)).isInstanceOf(NotFoundException.class).hasFieldOrPropertyWithValue("code", "USER_NOT_FOUND");
        assertThat(playerRepo.findById(p.getId()).orElseThrow().getOwnerId()).isEqualTo(alice.id());
    }
}
