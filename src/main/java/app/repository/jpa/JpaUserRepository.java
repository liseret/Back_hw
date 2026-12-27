package app.repository.jpa;

import app.domain.Role;
import app.domain.User;
import app.domain.exception.ConflictException;
import app.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
public class JpaUserRepository implements UserRepository {
    private static final long ACCOUNT_LOCK_KEY = 4243L;

    private final UserJpaRepository jpa;

    @PersistenceContext
    private EntityManager em;

    public JpaUserRepository(UserJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public User save(User u) {
        boolean isNew = u.id() == 0;
        UserEntity e;
        if (isNew) {
            e = UserEntity.create();
        }
        else {
            e = jpa.findById(u.id()).orElseThrow(() -> new IllegalStateException("Пользователь " + u.id() + " не найден"));
        }

        e.setLogin(u.login());
        e.setPasswordHash(u.passwordHash());
        e.setRole(u.role().name());
        try {
            return toDomain(jpa.saveAndFlush(e));
        }
        catch (DataIntegrityViolationException ex) {

            if (isNew) throw new ConflictException("DUPLICATE_LOGIN", "Пользователь с таким логином уже существует");
            throw ex;
        }
    }

    @Override
    public Optional<User> findById(int id) {
        return jpa.findById(id).map(JpaUserRepository::toDomain);
    }

    @Override
    public Optional<User> findByLogin(String login) {
        return jpa.findByLoginIgnoreCase(login).map(JpaUserRepository::toDomain);
    }

    @Override
    public List<User> findAll() {
        return jpa.findAllByOrderByIdAsc().stream().map(JpaUserRepository::toDomain).toList();
    }

    @Override
    public void delete(int id) {
        jpa.deleteById(id);
        jpa.flush();
    }

    @Override
    public boolean existsByLogin(String login) {
        return jpa.existsByLoginIgnoreCase(login);
    }

    @Override
    public int countByRole(Role role) {
        return (int) jpa.countByRole(role.name());
    }

    @Override
    public void lockAccountChanges() {
        em.createNativeQuery("select 1 from (select pg_advisory_xact_lock(" + ACCOUNT_LOCK_KEY + ")) t").getSingleResult();
    }

    static User toDomain(UserEntity e) {
        return new User(e.getId(), e.getLogin(), e.getPasswordHash(), Role.valueOf(e.getRole()));
    }
}
