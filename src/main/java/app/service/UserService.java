package app.service;

import app.domain.*;
import app.domain.exception.ConflictException;
import app.domain.exception.ForbiddenException;
import app.domain.exception.NotFoundException;
import app.domain.exception.ValidationException;
import app.repository.PlayerRepository;
import app.repository.UserRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Transactional
public class UserService {
    private static final Pattern LOGIN = Pattern.compile("[A-Za-z0-9_.-]{3,32}");
    private static final int MIN_PASSWORD = 6;
    private static final int MAX_PASSWORD = 72;

    private final UserRepository users;
    private final PlayerRepository players;
    private final PasswordHasher hasher;

    public UserService(UserRepository users, PlayerRepository players, PasswordHasher hasher) {
        this.users = users;
        this.players = players;
        this.hasher = hasher;
    }

    public User register(String login, String password) {
        login = login == null ? "" : login.trim();
        if (!LOGIN.matcher(login).matches())
            throw new ValidationException("INVALID_LOGIN", "Логин: 3–32 символа, допустимы латинские буквы, цифры, _ . -");
        if (password == null || password.length() < MIN_PASSWORD || password.length() > MAX_PASSWORD)
            throw new ValidationException("INVALID_PASSWORD", "Пароль: от " + MIN_PASSWORD + " до " + MAX_PASSWORD + " символов");
        if (users.existsByLogin(login))
            throw new ConflictException("DUPLICATE_LOGIN", "Пользователь с таким логином уже существует");
        return users.save(new User(0, login, hasher.hash(password), Role.USER));
    }

    @Transactional(readOnly = true)
    public User getUser(Actor actor, int id) {
        if (!actor.admin() && actor.userId() != id)
            throw new ForbiddenException("FORBIDDEN", "Можно смотреть только свою учётную запись");
        return findUser(id);
    }

    @Transactional(readOnly = true)
    public List<User> listUsers(Actor actor) {
        requireAdmin(actor);
        return users.findAll();
    }

    public User setRole(Actor actor, int userId, String roleName) {
        requireAdmin(actor);
        Role role = parseRole(roleName);
        users.lockAccountChanges();
        User u = findUser(userId);
        if (u.role() == Role.ADMIN && role != Role.ADMIN && users.countByRole(Role.ADMIN) <= 1)
            throw new ConflictException("LAST_ADMIN", "Нельзя лишить прав последнего администратора");
        return users.save(new User(u.id(), u.login(), u.passwordHash(), role));
    }

    public void deleteUser(Actor actor, int userId) {
        requireAdmin(actor);
        users.lockAccountChanges();
        User u = findUser(userId);
        if (u.id() == actor.userId())
            throw new ConflictException("SELF_DELETE", "Администратор не может удалить свою учётную запись");
        if (u.role() == Role.ADMIN && users.countByRole(Role.ADMIN) <= 1)
            throw new ConflictException("LAST_ADMIN", "Нельзя удалить последнего администратора");
        users.delete(userId);
    }


    public Player changePlayerOwner(Actor actor, int playerId, int newOwnerId) {
        requireAdmin(actor);
        PlayerState p = players.findByIdForUpdate(playerId)
                .orElseThrow(() -> new NotFoundException("PLAYER_NOT_FOUND", "Игрок не найден"));
        findUser(newOwnerId);
        p.setOwnerId(newOwnerId);
        return players.save(p).snapshot();
    }

    private void requireAdmin(Actor actor) {
        if (!actor.admin())
            throw new ForbiddenException("ADMIN_ONLY", "Операция доступна только администратору");
    }
    private User findUser(int id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("USER_NOT_FOUND", "Пользователь не найден"));
    }
    private Role parseRole(String name) {
        try {
            return Role.valueOf(name == null ? "" : name.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ValidationException("INVALID_ROLE", "role должна быть USER или ADMIN");
        }
    }
}
