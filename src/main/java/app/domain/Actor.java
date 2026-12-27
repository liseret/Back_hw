package app.domain;

public record Actor(int userId, boolean admin) {
    public static Actor of(User u) {
        return new Actor(u.id(), u.role() == Role.ADMIN);
    }
}
