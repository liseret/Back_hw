package app.repository;

import app.domain.Role;
import app.domain.User;

import java.util.*;

public class InMemoryUserRepository implements UserRepository {
    private final Map<Integer, User> users = new LinkedHashMap<>();
    private int nextId = 1;

    @Override
    public User save(User u) {
        User stored = u.id() == 0 ? new User(nextId++, u.login(), u.passwordHash(), u.role()) : u;
        users.put(stored.id(), stored);
        return stored;
    }
    @Override
    public Optional<User> findById(int id) {
        return Optional.ofNullable(users.get(id));
    }
    @Override
    public Optional<User> findByLogin(String login) {
        return users.values().stream().filter(u -> u.login().equalsIgnoreCase(login)).findFirst();
    }
    @Override
    public List<User> findAll() {
        return new ArrayList<>(users.values());
    }
    @Override
    public void delete(int id) {
        users.remove(id);
    }
    @Override
    public boolean existsByLogin(String login) {
        return findByLogin(login).isPresent();
    }
    @Override
    public int countByRole(Role role) {
        return (int) users.values().stream().filter(u -> u.role() == role).count();
    }
    @Override
    public void lockAccountChanges() {
    }
}
