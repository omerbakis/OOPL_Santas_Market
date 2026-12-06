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

    /** Converts a JDBC error into a message for the user.
     * @param error Exception reported by JDBC.
     * @return A message describing the database error and how the user can respond.
     */
    static String databaseMessage(SQLException error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.net.SocketTimeoutException || cause instanceof SQLTimeoutException) {
                return msg("MySQL zamanında yanıt vermedi. Bağlantıyı kontrol edin. İşlemi tekrarlamadan önce sonucun kaydedilip kaydedilmediğine bakın.",
                        "MySQL did not respond in time. Check the connection and verify the result before repeating the operation.");
            }
        }
        if (error.getErrorCode() == 1062) return msg("Bu kayıt zaten var. Farklı bir değer girin.", "This entry already exists. Enter a different value.");
        return msg("Veritabanı işlemi tamamlanamadı (SQLState ", "Database operation failed (SQLState ") + error.getSQLState() + msg("). Bağlantıyı ve kurulumu kontrol edin.", "). Check the connection and setup.");
    }
    /** Displays the actions available to the user's current role and handles invalid selections.
     * @param in Terminal input for the session.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void session(ConsoleInput in, User user) throws SQLException {
        while (true) {
            String store = "";
            try (Connection c = Database.open()) {
                user = AccountService.load(c, user.id());
                if (user.canSell()) {
                    try (var ps = Database.prepare(c, "SELECT COALESCE(store_name,username) FROM users WHERE user_id=?", user.id()); var row = ps.executeQuery()) {
                        if (row.next()) store = "  |  " + row.getString(1);
                    }
                }
            }
            Terminal.page(user.fullName() + "  |  " + term(user.role()) + store);
            System.out.println(msg("1 Katalog / arama   18 Satın aldığım ürüne puan ver", "1 Catalog / search   18 Rate purchased product"));
            if (user.canSell()) System.out.println(msg("12 Ürün ekle   13 Ürün güncelle   14 Ürünü satıştan kaldır   24 Ürünlerim   25 Mağaza adı", "12 Add product   13 Edit product   14 Withdraw product   24 My products   25 Rename store"));
            System.out.println(msg("2 Sepete ekle   3 Sepetten çıkar   4 Sepeti gör   23 Sepetteki adedi değiştir   15 COD ödeme   19 Kuponlarım ve çekiliş haklarım   20 Kupon çekilişi", "2 Add to cart   3 Remove from cart   4 View cart   23 Change quantity   15 COD checkout   19 My coupons and eligible orders   20 Draw a coupon"));
            if (user.role().equals("Customer")) System.out.println(msg("5 Satıcılığa başvur", "5 Apply to become a seller"));
            if (user.canReview()) System.out.println(msg("6 Kullanıcılar ve başvurular   7 Tüm ürünler   8 Başvuru kararı   9 Kararımı geri al", "6 Users and applications   7 All products   8 Review application   9 Undo decision"));
            System.out.println(msg("10 Profilimi düzenle   11 Profil değişikliğini geri al", "10 Edit my profile   11 Undo profile change"));
            System.out.println(msg("16 Alış geçmişim", "16 My purchases"));
            if (user.canSell()) System.out.println(msg("17 Satış geçmişim", "17 My sales"));
            System.out.println(msg("0 Oturumu kapat   /geri Vazgeç", "0 Log out   /back Cancel"));
            try {
                int choice = in.number(msg("Seçim", "Choice"));
                if (choice == 0) return;
                try (Connection c = Database.open()) {
                    user = AccountService.load(c, user.id());
                    c.setAutoCommit(false);
                    in.receipt(null);
                    try {
                        perform(in, c, user, choice);
                        c.commit();
                        in.showReceipt();
                        if (choice != 16) Terminal.waitForMenu();
                    } catch (SQLException | RuntimeException error) {
                        try { c.rollback(); } catch (SQLException cleanup) { error.addSuppressed(cleanup); }
                        throw error;
                    }
                }
            } catch (IllegalArgumentException error) {
                System.out.println("\u001b[31m" + error.getMessage() + "\u001b[0m");
            } catch (SQLException error) {
                if (error.getSQLState() != null && error.getSQLState().startsWith("08")) throw error;
                System.out.println("\u001b[31m" + databaseMessage(error) + "\u001b[0m");
            }
        }
    }

    /** Dispatches the selected action to its screen.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @param choice Menu option number.
     * @throws SQLException If the database operation fails.
     */
    private static void perform(ConsoleInput in, Connection c, User user, int choice) throws SQLException {
        switch (choice) {
            case 1 -> CatalogScreen.browse(in, c, user);
            case 2 -> CartScreen.add(in, c, user);
            case 3 -> CartScreen.remove(in, c, user);
            case 23 -> CartScreen.quantity(in, c, user);
            case 4 -> CartScreen.show(in, c, user);
            case 5 -> {
                Database.require(user.role().equals("Customer"), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                AdminScreen.apply(in, c, user);
            }
            case 6 -> {
                Database.require(user.canReview(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                AdminScreen.users(in, c, user);
            }
            case 7 -> {
                Database.require(user.canReview(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                AdminScreen.products(in, c, user);
            }
            case 8 -> {
                Database.require(user.canReview(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                AdminScreen.decide(in, c, user);
            }
            case 9 -> {
                Database.require(user.canReview(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                AdminScreen.undo(in, c, user);
            }
            case 10 -> ProfileScreen.edit(in, c, user);
            case 11 -> ProfileScreen.undo(in, c, user);
            case 12 -> {
                Database.require(user.canSell(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                CatalogScreen.create(in, c, user);
            }
            case 25 -> {
                shop.admin.SellerApplicationService.renameStore(c, user.id(), in.storeName(msg("Yeni mağaza adı", "New store name")));
                in.receipt(msg("Mağaza adı güncellendi.", "Store renamed."));
            }
            case 24 -> CatalogScreen.own(c, user);
            case 13 -> {
                Database.require(user.canSell(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                CatalogScreen.edit(in, c, user);
            }
            case 14 -> {
                Database.require(user.canSell(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                CatalogScreen.remove(in, c, user);
            }
            case 15 -> CartScreen.checkout(in, c, user);
            case 16 -> ReportScreen.purchases(in, c, user);
            case 17 -> {
                Database.require(user.canSell(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                ReportScreen.sales(in, c, user);
            }
            case 18 -> CatalogScreen.rate(in, c, user);
            case 19 -> CartScreen.coupons(in, c, user);
            case 20 -> CartScreen.claim(in, c, user);
            default -> throw new IllegalArgumentException(msg("Listeden geçerli bir seçim girin.", "Choose a valid menu option."));
        }
    }
}
