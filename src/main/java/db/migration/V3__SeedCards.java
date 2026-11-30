package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class V3__SeedCards extends BaseJavaMigration {

    private static final int MAX_CARDS = 5;

    private record Seed(String name, String type, String rarity, String art) {}

    @Override
    public void migrate(Context context) throws Exception {
        Connection con = context.getConnection();
        int count = scalar(con, "SELECT count(*) FROM cards", null);
        boolean legendaryExists = scalar(con, "SELECT count(*) FROM cards WHERE rarity = 'LEGENDARY'", null) > 0;

        for (Seed s : seeds()) {
            if (count >= MAX_CARDS) break;
            if (scalar(con, "SELECT count(*) FROM cards WHERE lower(name) = lower(?)", s.name()) > 0) continue;
            if (s.rarity().equals("LEGENDARY") && legendaryExists) continue;
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO cards (name, type, rarity, art) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, s.name());
                ps.setString(2, s.type());
                ps.setString(3, s.rarity());
                ps.setString(4, s.art());
                ps.executeUpdate();
            }
            count++;
            if (s.rarity().equals("LEGENDARY")) legendaryExists = true;
        }
    }

    private static int scalar(Connection con, String sql, String param) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            if (param != null) ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private static Seed[] seeds() {
        return new Seed[]{
                new Seed("Pikachu", "ELECTRIC", "COMMON",
                            "`;-.          ___,\n" +
                                "  `.`\\_...._/`.-`\"\n" +
                                "    \\        /      ,\n" +
                                "    /()   () \\    .' `-._\n" +
                                "   |)  .    () \\  /   _.'\n" +
                                "   \\  -'-     ,; '. <\n" +
                                "    ;.__     ,;|   > \\\n" +
                                "   / ,    / ,  |.-'.-'\n" +
                                "  (_/    (_/ ,;|.<`\n" +
                                "    \\    ,     ;-`\n" +
                                "     >   \\    /\n" +
                                "    (_,-'`> .'\n" +
                                "jgs       (_,'"),
                new Seed("Mew", "PSYCHIC", "LEGENDARY",
                            "         .-. \\_/ .-.\n" +
                                "         \\.-\\/=\\/.-/\n" +
                                "      '-./___|=|___\\.-'\n" +
                                "     .--| \\|/`\"`\\|/ |--.\n" +
                                "    (((_)\\  .---.  /(_)))\n" +
                                "     `\\ \\_`-.   .-'_/ /`_\n" +
                                "       '.__       __.'(_))\n" +
                                "           /     \\     //\n" +
                                "          |       |__.'/\n" +
                                "          \\       /--'`\n" +
                                "jgs   .--,-' .--. '----.\n" +
                                "     '----`--'  '--`----'"),
                new Seed("Bulbasaur", "GRASS", "COMMON",
                            "             `;,;.;,;.;.'\n" +
                                "              ..:;:;::;: \n" +
                                "        ..--''' '' ' ' '''--.  \n" +
                                "      /' .   .'        '.   .`\\\n" +
                                "     | /    /            \\   '.|\n" +
                                "     | |   :             :    :|\n" +
                                "   .'| |   :             :    :|\n" +
                                " ,: /\\ \\.._\\ __..===..__/_../ /`.\n" +
                                "|'' |  :.|  `'          `'  |.'  ::.\n" +
                                "|   |  ''|    :'';          | ,  `''\\\n" +
                                "|.:  \\/  | /'-.`'   ':'.-'\\ |  \\,   |\n" +
                                "| '  /  /  | / |...   | \\ |  |  |';'|\n" +
                                " \\ _ |:.|  |_\\_|`.'   |_/_|  |.:| _ |\n" +
                                "/,.,.|' \\__       . .      __/ '|.,.,\\\n" +
                                "     | ':`.`----._____.---'.'   |\n" +
                                "l42   \\   `:\"\"\"-------'\"\"' |   |\n" +
                                "       ',-,-',             .'-=,=,"),
                new Seed("Wigglytuff", "FAIRY", "COMMON",
                            "                     .~~-.      _.    \n" +
                                "                   .''..    (_~)  ) _.-'. ;   \n" +
                                "                   '.'..'..-(_~ _-'*. .'.'    \n" +
                                "                     ''.'.. _ ~~  _  ';'      \n" +
                                "                      .''. (_)   (_)  '.      \n" +
                                "                      ;      \"...\"     '.     \n" +
                                "                  .''.'.   .''`-'''.    '.''. \n" +
                                "                  '.  '   ;         ;    ;  ; \n" +
                                "                    '.   ;           ;   ' ;  \n" +
                                "                     '.  ;           ;    ;   \n" +
                                "                      '.  ;         ;   .'    \n" +
                                "                      .'...:..___..:..':.     \n" +
                                "                   .''     ..'    '...   ~)   \n" +
                                "                  (.....'''           ''''"),
                new Seed("Psyduck", "WATER", "COMMON",
                            "⠀⠀⠀⠀⠀⠀⠀⠀⣤⡀⠀⣶⡄\n" +
                                "⠀⠀⠀⠀⠀⠀⠀⠀⠙⣿⣆⣿⡇\n" +
                                "⠀⠀⠀⠀⠀⠀⠀⠸⣷⣮⣿⣿⣄⣀⣀\n" +
                                "⠀⠀⠀⠀⠀⢀⡠⠒⠉⠀⠀⠀⠀⠀⠀⠈⠁⠲⢖⠒⡀\n" +
                                "⠀⠀⠀⡠⠴⣏⠀⢀⡀⠀⢀⡀⠀⠀⠀⡀⠀⠀⡀⠱⡈⢄\n" +
                                "⠀⠀⢠⠁⠀⢸⠐⠁⠀⠄⠀⢸⠀⠀⢎⠀⠂⠀⠈⡄⢡⠀⢣\n" +
                                "⠀⢀⠂⠀⠀⢸⠈⠢⠤⠤⠐⢁⠄⠒⠢⢁⣂⡐⠊⠀⡄⠸\n" +
                                "⠀⡘⠀⠀⠀⢸⠀⢠⠐⠒⠈⠀⠀⠀⠀⠀⠀⠈⢆⠜⠀⠀⢸\n" +
                                "⠀⡇⠀⠀⠀⠀⡗⢺⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠑⡄⢀⠎\n" +
                                "⠀⢃⠀⠀⠀⢀⠃⢠⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⢀⠷⡃\n" +
                                "⠀⠈⠢⣤⠀⠈⠀⠀⠑⠠⠤⣀⣀⣀⣀⣀⡀⠤⠒⠁⢡\n" +
                                "⡀⣀⠀⡆⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⢘\n" +
                                "⠑⢄⠉⢳⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⡸\n" +
                                "⠀⠀⠑⠢⢱⣄⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⠀⢀⡴⠁\n" +
                                "⠀⠀⠀⠀⢀⠠⠓⠢⠤⣀⣀⡀⠀⣀⣀⡀⠤⠒⠑⢄\n" +
                                "⠀⠀⠀⠰⠥⠤⢄⢀⡠⠄⡈⡀⠀⣇⣀⠠⢄⠀⠒⠤⠣")
        };
    }
}
