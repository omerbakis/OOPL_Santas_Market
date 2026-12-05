package shop.admin;

import static shop.ui.Language.msg;

import java.sql.*;
import shop.db.Database;

/** Manages seller applications, administrative review and decision history. */
public class SellerApplicationService {
    /** Prevents instantiation of this utility class. */
    private SellerApplicationService() {}

    /** Checks administrative permission against the current account record.
     * @param c JDBC connection for the operation.
     * @param adminId Administrator making the decision or running the query.
     * @throws SQLException If the database operation fails.
     */
    public static void requireAdmin(Connection c, int adminId) throws SQLException {
        Database.require(Database.exists(c, "SELECT user_id FROM users WHERE user_id=? AND role='Admin'", adminId), msg("Admin yetkisi gerekli.", "Administrator access required."));
    }
    /** Submits an eligible customer's seller application for review.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @throws SQLException If the database operation fails.
     * @param storeName requested store name
     */
    public static void apply(Connection c, int userId, String storeName) throws SQLException {
        int count = Database.update(c, "UPDATE users SET store_name=?,seller_status='PENDING',seller_revision=seller_revision+1 "
                + "WHERE user_id=? AND role='Customer' AND seller_status IN ('NONE','REJECTED')", validStoreName(storeName), userId);
        Database.require(count == 1, msg("Başvuru bekliyor veya rol başvuruya uygun değil.", "Your application is pending or your account is ineligible."));
    }
    /** Validates and trims the store name.
     * @param value proposed store name
     * @return trimmed store name
     */
    private static String validStoreName(String value) {
        String name = value.strip();
        Database.require(!name.isEmpty() && name.codePointCount(0, name.length()) <= 60
                && name.codePoints().noneMatch(Character::isISOControl),
                msg("Mağaza adı 1–60 yazdırılabilir karakter olmalı.", "Enter a store name of 1–60 printable characters."));
        return name;
    }

    /** Updates an approved seller's store name.
     * @param c database connection
     * @param name display name
     * @param userId account ID
     * @throws SQLException if the database operation fails
     */
    public static void renameStore(Connection c, int userId, String name) throws SQLException {
        int count = Database.update(c, "UPDATE users SET store_name=? WHERE user_id=? AND role='Seller' AND seller_status='APPROVED'",
                validStoreName(name), userId);
        Database.require(count == 1, msg("Onaylı satıcı yetkisi gerekli.", "An approved seller account is required."));
    }

    /** Records the decision on a pending application and the administrator who made it.
     * @param c JDBC connection for the operation.
     * @param adminId Administrator making the decision or running the query.
     * @param applicantId Applicant ID.
     * @param approved True to approve the application, false to reject it.
     * @throws SQLException If the database operation fails.
     */
    public static void decide(Connection c, int adminId, int applicantId, boolean approved) throws SQLException {
        requireAdmin(c, adminId);
        int count = Database.update(c, "UPDATE users SET role=?,seller_status=?,seller_revision=seller_revision+1 "
                + "WHERE user_id=? AND role='Customer' AND seller_status='PENDING'",
                approved ? "Seller" : "Customer", approved ? "APPROVED" : "REJECTED", applicantId);
        Database.require(count == 1, msg("Bekleyen başvuru bulunamadı.", "No pending application found."));
        Database.update(c, "INSERT INTO seller_decisions(admin_id,applicant_id,revision) "
                + "SELECT ?,user_id,seller_revision FROM users WHERE user_id=?", adminId, applicantId);
    }
    /** Returns an administrator's latest eligible decision to pending review.
     * @param c JDBC connection for the operation.
     * @param adminId Administrator making the decision or running the query.
     * @throws SQLException If the database operation fails.
     */
    public static void undoDecision(Connection c, int adminId) throws SQLException {
        undoDecision(c, adminId, 0);
    }

    /** Checks that the decision shown in the preview is still eligible for undo.
     * @param c connection for the operation
     * @param adminId administrator
     * @param expected displayed decision ID, or zero for the latest decision
     * @throws SQLException if the query fails
     */
    public static void undoDecision(Connection c, int adminId, int expected) throws SQLException {
        requireAdmin(c, adminId);
        String sql = "SELECT d.decision_id,d.applicant_id,d.revision FROM seller_decisions d JOIN users u ON u.user_id=d.applicant_id "
                + "WHERE d.admin_id=? AND NOT d.undone AND d.revision=u.seller_revision ORDER BY d.decision_id DESC LIMIT 1 FOR UPDATE";
        try (PreparedStatement ps = Database.prepare(c, sql, adminId); ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Geri alınabilir kararınız yok.", "You have no decisions to undo."));
            Database.require(expected == 0 || expected == rows.getInt(1), msg("Karar değişti. Tekrar inceleyin.", "The decision has changed. Review it again."));
            int count = Database.update(c, "UPDATE users SET role='Customer',seller_status='PENDING',seller_revision=seller_revision+1 "
                    + "WHERE user_id=? AND seller_revision=?", rows.getInt(2), rows.getInt(3));
            Database.require(count == 1, msg("Karar daha sonra değişti.", "The decision has since changed."));
            Database.update(c, "UPDATE seller_decisions SET undone=TRUE WHERE decision_id=?", rows.getInt(1));
        }
    }
    /** Lists accounts and application statuses without exposing password fields.
     * @param c JDBC connection for the operation.
     * @param adminId Administrator making the decision or running the query.
     * @throws SQLException If the database operation fails.
     */
    public static void users(Connection c, int adminId) throws SQLException {
        requireAdmin(c, adminId);
        Database.table(c, "SELECT user_id,username,name,surname,role,seller_status,store_name FROM users ORDER BY user_id");
    }
    /** Lists all products, including those withdrawn from sale.
     * @param c JDBC connection for the operation.
     * @param adminId Administrator making the decision or running the query.
     * @throws SQLException If the database operation fails.
     */
    public static void products(Connection c, int adminId) throws SQLException {
        requireAdmin(c, adminId);
        Database.table(c, "SELECT product_id," + shop.ui.Language.msg("p.name", "COALESCE(p.name_en,p.name)") + " AS name,COALESCE(u.store_name,u.username) AS store_name,category,price,vat,ROUND(price*(1+vat/100),2) AS gross_unit,stock,active FROM products p JOIN users u ON u.user_id=p.seller_id ORDER BY product_id");
    }
}
