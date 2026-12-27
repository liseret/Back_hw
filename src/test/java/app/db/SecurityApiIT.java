package app.db;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityApiIT extends AbstractDbIT {

    record Resp(int status, String body) {}

    private final HttpClient http = HttpClient.newHttpClient();

    private int aliceUserId;
    private int bobUserId;
    private int adminUserId;

    @BeforeEach
    void ids() {
        adminUserId = admin.userId();
        aliceUserId = alice.userId();
        bobUserId = bob.userId();
    }

    private Resp call(String method, String path, String login, String body) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Content-Type", "application/json");
            if (login != null)
                b.header("Authorization", "Basic " + Base64.getEncoder()
                        .encodeToString((login + ":password1").getBytes(StandardCharsets.UTF_8)));
            b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
            HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Resp(r.statusCode(), r.body());
        }
        catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static int idOf(Resp r) {
        Matcher m = Pattern.compile("\"id\":(\\d+)").matcher(r.body());
        assertThat(m.find()).as(r.body()).isTrue();
        return Integer.parseInt(m.group(1));
    }

    private int createCard(String name) {
        Resp r = call("POST", "/cards", "root",
                "{\"name\":\"" + name + "\",\"type\":\"T\",\"rarity\":\"COMMON\",\"art\":\"art\"}");
        assertThat(r.status()).as(r.body()).isEqualTo(201);
        return idOf(r);
    }

    private int createPlayer(String login, String name) {
        Resp r = call("POST", "/players", login, "{\"name\":\"" + name + "\"}");
        assertThat(r.status()).as(r.body()).isEqualTo(201);
        return idOf(r);
    }


    @Test
    void requestsWithoutCredentialsAreRejected() {
        assertThat(call("GET", "/cards", null, null).status()).isEqualTo(401);
        assertThat(call("GET", "/players", null, null).status()).isEqualTo(401);
        assertThat(call("POST", "/players", null, "{\"name\":\"x\"}").status()).isEqualTo(401);
        assertThat(count("select count(*) from players")).isZero();
    }

    @Test
    void wrongPasswordOrUnknownUserIsRejected() {
        assertThat(call("GET", "/cards", "nobody", null).status()).isEqualTo(401);
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/cards"))
                    .header("Authorization", "Basic " + Base64.getEncoder().encodeToString("alice:wrong".getBytes()))
                    .GET().build();
            assertThat(http.send(r, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void registrationIsOpenAndCreatesPlainUser() {
        Resp r = call("POST", "/auth/register", null, "{\"login\":\"newbie\",\"password\":\"password1\"}");

        assertThat(r.status()).isEqualTo(201);
        assertThat(r.body()).contains("\"login\":\"newbie\"").contains("\"role\":\"USER\"").doesNotContain("password");
        assertThat(call("GET", "/auth/me", "newbie", null).status()).isEqualTo(200);
    }

    @Test
    void registrationRejectsDuplicateLoginIgnoringCase() {
        assertThat(call("POST", "/auth/register", null, "{\"login\":\"ALICE\",\"password\":\"password1\"}").status())
                .isEqualTo(409);
        assertThat(count("select count(*) from users where lower(login) = 'alice'")).isEqualTo(1);
    }

    @Test
    void registrationValidatesInput() {
        assertThat(call("POST", "/auth/register", null, "{\"login\":\"ab\",\"password\":\"password1\"}").status()).isEqualTo(400);
        assertThat(call("POST", "/auth/register", null, "{\"login\":\"valid\",\"password\":\"123\"}").status()).isEqualTo(400);
        assertThat(call("POST", "/auth/register", null, "{\"login\":\"valid\"}").status()).isEqualTo(400);
        assertThat(call("POST", "/auth/register", null, "").status()).isEqualTo(400);
        assertThat(count("select count(*) from users where login = 'valid'")).isZero();
    }

    @Test
    void registrationCannotChooseRole() {
        Resp r = call("POST", "/auth/register", null, "{\"login\":\"sneaky\",\"password\":\"password1\",\"role\":\"ADMIN\"}");


        assertThat(r.status()).isIn(201, 400);
        assertThat(count("select count(*) from users where login = 'sneaky' and role = 'ADMIN'")).isZero();
    }

    @Test
    void userCannotChangeCatalogButCanReadIt() {
        int cardId = createCard("Pikachu");
        String card = "{\"name\":\"Hack\",\"type\":\"T\",\"rarity\":\"COMMON\",\"art\":\"art\"}";

        assertThat(call("GET", "/cards", "alice", null).status()).isEqualTo(200);
        assertThat(call("POST", "/cards", "alice", card).status()).isEqualTo(403);
        assertThat(call("PUT", "/cards/" + cardId, "alice", card).status()).isEqualTo(403);
        assertThat(call("DELETE", "/cards/" + cardId, "alice", null).status()).isEqualTo(403);

        assertThat(count("select count(*) from cards")).isEqualTo(1);
        assertThat(count("select count(*) from cards where name = 'Pikachu'")).isEqualTo(1);
    }

    @Test
    void adminCanChangeCatalog() {
        int cardId = createCard("Pikachu");

        assertThat(call("PUT", "/cards/" + cardId, "root",
                "{\"name\":\"Raichu\",\"type\":\"T\",\"rarity\":\"COMMON\",\"art\":\"art\"}").status()).isEqualTo(200);
        assertThat(call("DELETE", "/cards/" + cardId, "root", null).status()).isEqualTo(200);
        assertThat(count("select count(*) from cards")).isZero();
    }


    @Test
    void playerBelongsToCreator() {
        int id = createPlayer("alice", "ash");

        assertThat(count("select owner_id from players where id = ?", id)).isEqualTo(aliceUserId);
    }

    @Test
    void foreignPlayerIsProtected_dataUnchanged() {
        createCard("Pikachu");
        int ash = createPlayer("alice", "ash");
        assertThat(call("POST", "/players/" + ash + "/draw", "alice", null).status()).isEqualTo(200);

        assertThat(call("GET", "/players/" + ash, "bob", null).status()).isEqualTo(403);
        assertThat(call("GET", "/players/" + ash + "/cards", "bob", null).status()).isEqualTo(403);
        assertThat(call("PUT", "/players/" + ash, "bob", "{\"name\":\"stolen\"}").status()).isEqualTo(403);
        assertThat(call("POST", "/players/" + ash + "/draw", "bob", null).status()).isEqualTo(403);
        assertThat(call("DELETE", "/players/" + ash, "bob", null).status()).isEqualTo(403);

        assertThat(count("select count(*) from players where id = ? and name = 'ash'", ash)).isEqualTo(1);
        assertThat(count("select coalesce(sum(quantity), 0) from player_cards where player_id = ?", ash)).isEqualTo(1);
    }

    @Test
    void publicListShowsAllPlayersButNoCollections() {
        createCard("Pikachu");
        int ash = createPlayer("alice", "ash");
        createPlayer("bob", "gary");
        call("POST", "/players/" + ash + "/draw", "alice", null);

        Resp r = call("GET", "/players", "bob", null);

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body()).contains("\"name\":\"ash\"").contains("\"name\":\"gary\"")
                .doesNotContain("collection").doesNotContain("cards");
    }

    @Test
    void detailedListShowsOnlyOwnPlayersForUserAndEveryoneForAdmin() {
        createCard("Pikachu");
        createPlayer("alice", "ash");
        createPlayer("bob", "gary");

        Resp forBob = call("GET", "/players?include=cards", "bob", null);
        Resp forAdmin = call("GET", "/players?include=cards", "root", null);

        assertThat(forBob.body()).contains("gary").doesNotContain("ash");
        assertThat(forAdmin.body()).contains("gary").contains("ash");
    }

    @Test
    void adminCanViewRenameAndDeleteAnyPlayerButNotPlayForThem() {
        createCard("Pikachu");
        int ash = createPlayer("alice", "ash");

        assertThat(call("GET", "/players/" + ash, "root", null).status()).isEqualTo(200);
        assertThat(call("POST", "/players/" + ash + "/draw", "root", null).status()).isEqualTo(403);
        assertThat(call("PUT", "/players/" + ash, "root", "{\"name\":\"renamed\"}").status()).isEqualTo(200);
        assertThat(call("DELETE", "/players/" + ash, "root", null).status()).isEqualTo(200);
        assertThat(count("select count(*) from players")).isZero();
    }



    @Test
    void userCanTransferToForeignPlayerButNotFromForeignPlayer() {
        int cardId = createCard("Pikachu");
        int ash = createPlayer("alice", "ash");
        int gary = createPlayer("bob", "gary");
        call("POST", "/players/" + ash + "/draw", "alice", null);
        Resp stolen = call("POST", "/players/" + ash + "/transfer", "bob",
                "{\"toPlayerId\":" + gary + ",\"cardId\":" + cardId + "}");
        assertThat(stolen.status()).isEqualTo(403);
        assertThat(count("select coalesce(sum(quantity), 0) from player_cards where player_id = ?", ash)).isEqualTo(1);
        assertThat(count("select coalesce(sum(quantity), 0) from player_cards where player_id = ?", gary)).isZero();
        Resp gift = call("POST", "/players/" + ash + "/transfer", "alice",
                "{\"toPlayerId\":" + gary + ",\"cardId\":" + cardId + "}");
        assertThat(gift.status()).isEqualTo(200);
        assertThat(count("select coalesce(sum(quantity), 0) from player_cards where player_id = ?", gary)).isEqualTo(1);
    }


    @Test
    void adminEndpointsAreClosedForUsersAndAnonymous() {
        assertThat(call("GET", "/admin/users", null, null).status()).isEqualTo(401);
        assertThat(call("GET", "/admin/users", "alice", null).status()).isEqualTo(403);
        assertThat(call("PUT", "/admin/users/" + bobUserId + "/role", "alice", "{\"role\":\"ADMIN\"}").status()).isEqualTo(403);
        assertThat(call("DELETE", "/admin/users/" + bobUserId, "alice", null).status()).isEqualTo(403);
        assertThat(count("select count(*) from users where role = 'ADMIN'")).isEqualTo(1);
        assertThat(count("select count(*) from users where id = ?", bobUserId)).isEqualTo(1);
    }

    @Test
    void adminListsUsersWithoutPasswordHashes() {
        Resp r = call("GET", "/admin/users", "root", null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body()).contains("alice").contains("bob").doesNotContain("password").doesNotContain("$2");
    }

    @Test
    void roleChangeTakesEffectImmediately() {
        assertThat(call("GET", "/admin/users", "bob", null).status()).isEqualTo(403);
        assertThat(call("PUT", "/admin/users/" + bobUserId + "/role", "root", "{\"role\":\"ADMIN\"}").status()).isEqualTo(200);
        assertThat(call("GET", "/admin/users", "bob", null).status()).isEqualTo(200);
        assertThat(call("PUT", "/admin/users/" + bobUserId + "/role", "root", "{\"role\":\"USER\"}").status()).isEqualTo(200);
        assertThat(call("GET", "/admin/users", "bob", null).status()).isEqualTo(403);
    }

    @Test
    void lastAdminAndSelfDeleteAreProtected() {
        assertThat(call("PUT", "/admin/users/" + adminUserId + "/role", "root", "{\"role\":\"USER\"}").status()).isEqualTo(409);
        assertThat(call("DELETE", "/admin/users/" + adminUserId, "root", null).status()).isEqualTo(409);
        assertThat(call("PUT", "/admin/users/" + bobUserId + "/role", "root", "{\"role\":\"GOD\"}").status()).isEqualTo(400);
        assertThat(call("PUT", "/admin/users/9999/role", "root", "{\"role\":\"USER\"}").status()).isEqualTo(404);
        assertThat(count("select count(*) from users where role = 'ADMIN'")).isEqualTo(1);
    }

    @Test
    void deletingUserRemovesTheirPlayersAndCollections() {
        createCard("Pikachu");
        int ash = createPlayer("alice", "ash");
        call("POST", "/players/" + ash + "/draw", "alice", null);
        assertThat(call("DELETE", "/admin/users/" + aliceUserId, "root", null).status()).isEqualTo(200);
        assertThat(count("select count(*) from players")).isZero();
        assertThat(count("select count(*) from player_cards")).isZero();
        assertThat(count("select count(*) from cards")).isEqualTo(1);
        assertThat(call("GET", "/cards", "alice", null).status()).isEqualTo(401);
    }

    @Test
    void adminCanHandPlayerToAnotherUser() {
        int legacy = createPlayer("root", "legacy");
        assertThat(call("PUT", "/admin/players/" + legacy + "/owner", "alice", "{\"userId\":" + aliceUserId + "}").status()).isEqualTo(403);
        assertThat(count("select owner_id from players where id = ?", legacy)).isEqualTo(adminUserId);
        assertThat(call("PUT", "/admin/players/" + legacy + "/owner", "root", "{\"userId\":" + aliceUserId + "}").status()).isEqualTo(200);
        assertThat(call("GET", "/players/" + legacy, "alice", null).status()).isEqualTo(200);
        assertThat(call("PUT", "/admin/players/" + legacy + "/owner", "root", "{\"userId\":9999}").status()).isEqualTo(404);
    }
}
