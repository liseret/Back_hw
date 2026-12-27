package app.security;

import app.domain.Actor;
import app.domain.Role;
import app.domain.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class AppUserDetails implements UserDetails {
    private final int id;
    private final String login;
    private final String passwordHash;
    private final Role role;

    public AppUserDetails(User user) {
        this.id = user.id();
        this.login = user.login();
        this.passwordHash = user.passwordHash();
        this.role = user.role();
    }

    public int id() {
        return id;
    }

    public Actor actor() {
        return new Actor(id, role == Role.ADMIN);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
    @Override
    public String getPassword() {
        return passwordHash;
    }
    @Override
    public String getUsername() {
        return login;
    }
}
