package app.domain;

public record UserInfo(int id, String login, String role) {
    public static UserInfo of(User u) {
        return new UserInfo(u.id(), u.login(), u.role().name());
    }
}
