package shop.app;

import java.sql.SQLException;
import shop.db.Database;
import static shop.ui.Language.msg;

/** Checks the terminal language and database connection during setup. */
public class Main {
    /** Starts the setup check.
     * @param args command line arguments
     */
    public static void main(String[] args) {
        new ConsoleInput().chooseLanguage();
        try (var connection = Database.open()) {
            System.out.println(msg("Bağlı şema: ", "Connected schema: ") + connection.getCatalog());
        } catch (SQLException error) {
            System.out.println(msg("Bağlantı hatası: ", "Connection error: ") + error.getSQLState());
        }
    }
}
