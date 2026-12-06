package shop.app;

import static shop.ui.Language.msg;

import java.sql.*;
import java.util.Map;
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
        if (error.getErrorCode() == 1213 || error.getErrorCode() == 1205) return msg("Kayıt başka bir işlemde. Menüyü yenileyip tekrar deneyin.", "This record is busy. Refresh the menu and try again.");
        if (error.getSQLState() != null && error.getSQLState().startsWith("08")) return msg("MySQL bağlantısını, portu ve SHOP_DB_URL ayarını kontrol edin. Tekrar giriş yapabilirsiniz.", "Check the MySQL connection, port and SHOP_DB_URL setting. You can log in again.");
        return msg("Veritabanı işlemi tamamlanamadı (SQLState ", "Database operation failed (SQLState ") + error.getSQLState() + msg("). Bağlantıyı ve kurulumu kontrol edin.", "). Check the connection and setup.");
    }
    /** Displays the actions available to the user's current role and handles invalid selections.
     * @param in Terminal input for the session.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void session(ConsoleInput in, User user) throws SQLException {
        String notice = null;
        while (true) {
            String application = null;
            String store = null;
            try (Connection c = Database.open()) {
                user = AccountService.load(c, user.id());
                if (user.canSell()) {
                    try (var ps = Database.prepare(c, "SELECT COALESCE(store_name,username) FROM users WHERE user_id=?", user.id()); var row = ps.executeQuery()) {
                        if (row.next()) store = row.getString(1);
                    }
                }
                if (user.role().equals("Customer")) application = AdminScreen.applicationStatus(c, user);
            }
            var actions = showMenu(user, application, store);
            if (notice != null) { System.out.println(notice); notice = null; }
            try {
                int selection = in.number(msg("Seçiminiz", "Your choice"));
                if (selection == 0) return;
                Database.require(selection >= 1 && selection <= actions.size(), msg("Ekrandaki seçeneklerden bir numara girin.", "Enter a number from the menu."));
                var action = actions.get(selection - 1);
                Terminal.page(action.getValue());
                int orderId;
                try (Connection c = Database.open()) {
                    user = AccountService.load(c, user.id());
                    c.setAutoCommit(false);
                    in.receipt(null);
                    try {
                        orderId = perform(in, c, user, action.getKey());
                        c.commit();
                        in.showReceipt();
                    } catch (SQLException | RuntimeException error) {
                        try { c.rollback(); } catch (SQLException cleanup) { cleanup.addSuppressed(error); throw cleanup; }
                        throw error;
                    }
                }
                if (orderId > 0 && (action.getKey() == 20 || in.confirm(msg("Kupon çekiliş hakkı kazandınız. Şimdi kullanılsın mı?", "You earned a coupon draw. Draw now?")))) {
                    shop.order.CouponService.Reward result;
                    try (Connection reward = Database.open()) {
                        reward.setAutoCommit(false);
                        try {
                            result = shop.order.CouponService.drawReward(reward, user.id(), orderId);
                            reward.commit();
                        } catch (SQLException | RuntimeException error) {
                            try { reward.rollback(); } catch (SQLException cleanup) { error.addSuppressed(cleanup); }
                            throw error;
                        }
                    }
                    System.out.println(result.description());
                }
                if (action.getKey() != 16) Terminal.waitForMenu();
            } catch (IllegalArgumentException error) {
                notice = error.getMessage();
            } catch (SQLException error) {
                if (error.getSQLState() != null && error.getSQLState().startsWith("08")) throw error;
                notice = databaseMessage(error);
            } catch (java.util.NoSuchElementException end) {
                throw end;
            } catch (RuntimeException unexpected) {
                notice = msg("İşlem tamamlanamadı. Menüden tekrar deneyebilirsiniz.", "Could not complete the operation. You can try again from the menu.");
            }
        }
    }

    /** Displays the actions available to the role and returns them in menu order.
     * @param user signed-in user
     * @param application current seller application status for customers
     * @param store current store name for sellers
     * @return action IDs in display order
     */
    static java.util.List<Map.Entry<Integer, String>> showMenu(User user, String application, String store) {
        java.util.List<Map.Entry<Integer, String>> actions = new java.util.ArrayList<>();
        String role = user.canSell() ? msg("Satıcı", "Seller") : user.canReview() ? msg("Yönetici", "Administrator") : msg("Müşteri", "Customer");
        Terminal.page(msg("Ana menü", "Main menu"));
        Terminal.openPanel();
        Terminal.panelRow(user.fullName() + "  ·  " + role, "");
        if (store != null) Terminal.panelRow(store, "");
        Terminal.divider();
        Terminal.heading(msg("Alışveriş", "Shopping"));
        option(actions, 1, msg("Ürünleri ara ve sırala", "Search and sort products"));
        option(actions, 2, msg("Sepete ürün ekle", "Add to cart"));
        option(actions, 3, msg("Sepetten ürün çıkar", "Remove from cart"));
        option(actions, 23, msg("Sepetteki adedi değiştir", "Change cart quantity"));
        option(actions, 4, msg("Sepetimi görüntüle", "View my cart"));
        option(actions, 15, msg("Kapıda ödeme ile satın al", "Check out with cash on delivery"));
        Terminal.heading(msg("Siparişler ve kuponlar", "Orders and coupons"));
        option(actions, 16, msg("Alış geçmişim", "My purchases"));
        option(actions, 18, msg("Satın aldığım ürüne puan ver", "Rate a purchased product"));
        option(actions, 19, msg("Kuponlarım ve çekiliş haklarım", "My coupons and eligible orders"));
        option(actions, 20, msg("Kupon çekilişine katıl", "Draw a coupon"));
        Terminal.heading(msg("Hesabım", "My account"));
        option(actions, 10, msg("Profilimi düzenle", "Edit my profile"));
        option(actions, 11, msg("Profil değişikliğini geri al", "Undo profile change"));
        if (user.role().equals("Customer")) {
            String label = switch (application) {
                case "PENDING" -> msg("Başvurum · İncelemede", "My application · Pending");
                case "REJECTED" -> msg("Başvuru reddedildi · Tekrar başvur", "Application rejected · Apply again");
                default -> msg("Satıcılığa başvur", "Apply to become a seller");
            };
            option(actions, 5, label);
        }
        if (user.canSell()) {
            Terminal.heading(msg("Satıcı işlemleri", "Seller tools"));
            option(actions, 12, msg("Ürün ekle", "Add product"));
            option(actions, 13, msg("Ürün güncelle", "Edit product"));
            option(actions, 14, msg("Ürünü satıştan kaldır", "Withdraw product"));
            option(actions, 17, msg("Satış geçmişim", "My sales"));
            option(actions, 21, msg("Satış istatistiklerim", "My sales statistics"));
            option(actions, 24, msg("Ürünlerim", "My products"));
            option(actions, 25, msg("Mağaza adını değiştir", "Rename store"));
        }
        if (user.canReview()) {
            Terminal.heading(msg("Yönetim", "Administration"));
            option(actions, 6, msg("Kullanıcıları ve başvuruları gör", "View users and applications"));
            option(actions, 7, msg("Tüm ürünleri görüntüle", "View all products"));
            option(actions, 8, msg("Satıcı başvurusunu değerlendir", "Review seller application"));
            option(actions, 9, msg("Başvuru kararımı geri al", "Undo my application decision"));
            option(actions, 22, msg("Sistem istatistikleri", "System statistics"));
        }
        Terminal.divider();
        Terminal.action(0, msg("Oturumu kapat", "Log out"));
        Terminal.panelRow(msg("Formdan dönmek için /geri yazın.", "Type /back to cancel a form."), "");
        Terminal.closePanel();
        return actions;
    }

    /** Adds the action to the menu and displays its selection number.
     * @param actions list of visible menu actions
     * @param id internal action ID
     * @param label action label shown to the user
     */
    private static void option(java.util.List<Map.Entry<Integer, String>> actions, int id, String label) {
        actions.add(Map.entry(id, label));
        Terminal.action(actions.size(), label);
    }

    /** Dispatches the selected action to its screen.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @param choice Menu option number.
     * @throws SQLException If the database operation fails.
     * @return order eligible for a requested or optional draw, otherwise zero
     */
    private static int perform(ConsoleInput in, Connection c, User user, int choice) throws SQLException {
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
            case 15 -> { return CartScreen.checkout(in, c, user); }
            case 16 -> ReportScreen.purchases(in, c, user);
            case 17 -> {
                Database.require(user.canSell(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                ReportScreen.sales(in, c, user);
            }
            case 18 -> CatalogScreen.rate(in, c, user);
            case 19 -> CartScreen.coupons(in, c, user);
            case 20 -> { return CartScreen.selectDrawOrder(in, c, user); }
            case 21 -> {
                Database.require(user.canSell(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                ReportScreen.sellerStats(in, c, user);
            }
            case 22 -> {
                Database.require(user.canReview(), msg("Bu işlem için yetkiniz yok.", "You do not have permission for this operation."));
                ReportScreen.adminStats(in, c, user);
            }
            default -> throw new IllegalArgumentException(msg("Listeden geçerli bir seçim girin.", "Choose a valid menu option."));
        }
        return 0;
    }
}
