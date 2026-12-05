package shop.app;

import static shop.ui.Language.msg;
import static shop.ui.Language.term;

import shop.account.*;
import shop.db.Database;
import java.sql.*;
import shop.admin.*;

/** Handles terminal input for administrative operations. */
final class AdminScreen {
    /** Prevents instantiation of this utility class. */
    private AdminScreen() {}

    /** Prompts the signed-in customer to apply for a seller account.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void apply(ConsoleInput in, Connection c, User user) throws SQLException {
        String status = applicationStatus(c, user);
        System.out.println(msg("Başvuru durumu: ", "Application status: ") + term(status));
        if (status.equals("PENDING") || status.equals("APPROVED")) return;
        SellerApplicationService.apply(c, user.id(), in.storeName(msg("Mağaza adı", "Store name")));
        in.receipt(msg("Başvuru gönderildi.", "Application submitted."));
    }

    /** Reads the account's current application status.
     * @param c database connection
     * @param user signed-in user
     * @return stored application status
     * @throws SQLException if the query fails
     */
    static String applicationStatus(Connection c, User user) throws SQLException {
        try (var ps = Database.prepare(c, "SELECT seller_status FROM users WHERE user_id=?", user.id());
             var rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Hesap bulunamadı.", "Account not found."));
            return rows.getString(1);
        }
    }

    /** Shows user accounts and seller applications to the administrator.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void users(ConsoleInput in, Connection c, User user) throws SQLException {
        SellerApplicationService.users(c, user.id());
    }

    /** Displays all products for administrative review.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void products(ConsoleInput in, Connection c, User user) throws SQLException {
        SellerApplicationService.products(c, user.id());
    }

    /** Prompts an administrator to approve or reject a seller application.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void decide(ConsoleInput in, Connection c, User user) throws SQLException {
        Database.table(c, "SELECT user_id AS ID,name AS Ad,surname AS Soyad,COALESCE(store_name,username) AS store_name FROM users WHERE seller_status='PENDING' ORDER BY user_id");
        var pending = new java.util.ArrayList<Integer>();
        try (var ps = Database.prepare(c, "SELECT user_id FROM users WHERE seller_status='PENDING'"); var rows = ps.executeQuery()) {
            while (rows.next()) pending.add(rows.getInt(1));
        }
        if (pending.isEmpty()) {
            System.out.println(msg("Bekleyen başvuru yok.", "No pending applications."));
            return;
        }
        int id = in.listed(msg("Bekleyen kullanıcı ID", "Pending applicant ID"), pending, null, false);
        int decision = in.range(msg("1 Onay  2 Ret", "1 Approve  2 Reject"), 1, 2, null);
        SellerApplicationService.decide(c, user.id(), id, decision == 1);
        in.receipt(msg("Karar kaydedildi.", "Decision recorded."));
    }

    /** Prompts the administrator to undo a previous application decision.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void undo(ConsoleInput in, Connection c, User user) throws SQLException {
        String sql = "SELECT d.decision_id,u.username,u.seller_status FROM seller_decisions d JOIN users u ON u.user_id=d.applicant_id "
                + "WHERE d.admin_id=? AND NOT d.undone AND d.revision=u.seller_revision ORDER BY d.decision_id DESC LIMIT 1";
        int decision;
        try (PreparedStatement ps = Database.prepare(c, sql, user.id()); ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Geri alınabilir kararınız yok.", "You have no decisions to undo."));
            decision = rows.getInt(1);
            System.out.printf("%s · %s → %s%n", rows.getString(2), term(rows.getString(3)), term("PENDING"));
        }
        if (in.confirm(msg("Bu karar geri alınsın mı?", "Undo this decision?"))) {
            SellerApplicationService.undoDecision(c, user.id(), decision);
            in.receipt(msg("Karar geri alındı.", "Decision reversed."));
        }
    }
}
