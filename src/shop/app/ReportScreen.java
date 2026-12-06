package shop.app;

import shop.account.*;
import shop.db.Database;
import java.sql.*;
import shop.reporting.*;

/** Handles terminal input for reports. */
final class ReportScreen {
    /** Prevents instantiation of this utility class. */
    private ReportScreen() {}

    /** Shows the signed-in user's purchase history.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void purchases(ConsoleInput in, Connection c, User user) throws SQLException {
        while (true) {
            Terminal.page(shop.ui.Language.msg("Alış geçmişim", "My purchases"));
            var orders = HistoryService.purchases(c, user.id());
            if (orders.isEmpty()) {
                Terminal.waitForMenu();
                return;
            }
            int order = in.listed(shop.ui.Language.msg("Detay için sipariş no (0: ana menü)",
                    "Order number for details (0: main menu)"), orders, null, true);
            if (order == 0) return;
            Terminal.page(shop.ui.Language.msg("Sipariş detayı", "Order details"));
            HistoryService.purchaseDetails(c, user.id(), order);
            in.text(shop.ui.Language.msg("Sipariş listesine dönmek için Enter", "Press Enter to return to your orders"));
        }
    }

    /** Shows the seller's sales history.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void sales(ConsoleInput in, Connection c, User user) throws SQLException {
        HistoryService.sales(c, user.id());
    }

    /** Shows the seller's sales statistics.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void sellerStats(ConsoleInput in, Connection c, User user) throws SQLException {
        StatisticsService.forSeller(c, user.id());
    }

    /** Shows statistics for the entire shop.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void adminStats(ConsoleInput in, Connection c, User user) throws SQLException {
        StatisticsService.forAdmin(c, user.id());
    }
}
