package shop.app;

import static shop.ui.Language.msg;
import static shop.ui.Language.term;

import java.sql.*;
import shop.account.*;
import shop.db.Database;

/** Displays the session menu and runs each operation in its own transaction. */
public class ShopMenu {
    /** Prevents instantiation of this utility class. */
    private ShopMenu() {}

    /** Describes a connection failure at sign-in. */
    static String databaseMessage(SQLException error) {
        return msg("Veritabanı hatası: ", "Database error: ") + error.getSQLState();
    }

    /** Shows the signed-in account and the available actions. */
    static void session(ConsoleInput in, User user) throws SQLException {
        while (true) {
            System.out.println(user.fullName() + "  |  " + term(user.role()));
            System.out.println(msg("1 Katalog", "1 Catalog"));
            System.out.println(msg("0 Oturumu kapat", "0 Log out"));
            int choice = in.range(msg("Seçim", "Choice"), 0, 1, null);
            if (choice == 0) return;
            try (Connection c = Database.open()) {
                CatalogScreen.browse(in, c, user);
            } catch (IllegalArgumentException cancel) {
                System.out.println(cancel.getMessage());
            }
        }
    }
}
