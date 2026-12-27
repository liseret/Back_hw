package app.repository;

import app.domain.Role;
import app.domain.User;

import java.util.List;
import java.util.Optional;

public interface UserRepository {
    User save(User user);
    Optional<User> findById(int id);
    Optional<User> findByLogin(String login);
    List<User> findAll();
    void delete(int id);
    boolean existsByLogin(String login);
    int countByRole(Role role);
    void lockAccountChanges();
}
