package shop.order;

import static shop.ui.Language.msg;

import java.sql.*;
import java.security.SecureRandom;
import java.math.*;
import shop.db.Database;

/** Manages one reward draw per order and single-use coupons belonging to a user. */
public class CouponService {
    /** Prevents instantiation of this utility class. */
    private CouponService() {}

    /** Shows eligible orders and available coupons together.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @throws SQLException If the database operation fails.
     */
    public static void list(Connection c, int userId) throws SQLException {
        listRights(c, userId);
        System.out.println(msg("Kuponlarınız (kullanılan sipariş boşsa kullanılabilir)", "Your coupons (available if no redemption order is shown)"));
        Database.table(c, "SELECT coupon_id,kind,amount,min_goods,source_order,used_order FROM coupons WHERE user_id=? ORDER BY coupon_id", userId);
    }
    /** Lists orders for which the user has not yet claimed a reward.
     * @param c connection for the operation
     * @param userId order owner
     * @return displayed order IDs
     * @throws SQLException if the query fails
     */
    public static java.util.List<Integer> listRights(Connection c, int userId) throws SQLException {
        var ids = new java.util.ArrayList<Integer>();
        try (var ps = Database.prepare(c, "SELECT o.order_id FROM orders o LEFT JOIN coupons k ON k.source_order=o.order_id WHERE o.buyer_id=? AND o.status='DELIVERED' AND k.coupon_id IS NULL ORDER BY o.order_id", userId); var rows = ps.executeQuery()) {
            while (rows.next()) ids.add(rows.getInt(1));
        }
        if (ids.isEmpty()) System.out.println(msg("Kullanılmamış çekiliş hakkınız yok. Her tamamlanan sipariş bir hak kazandırır.",
                "You have no unused draws. Each completed order earns one draw."));
        else System.out.println(msg("Çekiliş hakkı veren siparişler: ", "Orders eligible for a draw: ") + ids);
        return ids;
    }
    /** Awards the order's owner a single reward for the selected order.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @param orderId Delivered order ID.
     * @return The reward awarded for this order.
     * @throws SQLException If the database operation fails.
     */
    public static String claim(Connection c, int userId, int orderId) throws SQLException {
        return msg("Ödül: ", "Reward: ") + drawReward(c, userId, orderId).description() + ".";
    }

    /** Coupon terms awarded by a draw.
     * @param kind discount policy
     * @param amount percentage or fixed amount
     * @param minimum minimum tax-inclusive merchandise total
     */
    public record Reward(CouponKind kind, int amount, int minimum) {
        /** Returns the reward and its spending threshold in the session language.
         * @return localized coupon description
         */
        public String description() {
            String value = kind == CouponKind.PERCENT ? msg("%" + amount, amount + "%") : amount + " TL";
            return value + msg(" kupon (en az ", " coupon (minimum ") + minimum + " TL)";
        }
    }

    /** Creates one coupon and returns the exact terms inserted in the current transaction.
     * @param c transaction connection
     * @param userId owner of the order
     * @param orderId delivered order
     * @return terms of the awarded coupon
     * @throws SQLException if the database operation fails
     */
    public static Reward drawReward(Connection c, int userId, int orderId) throws SQLException {
        Database.require(Database.exists(c, "SELECT order_id FROM orders WHERE order_id=? AND buyer_id=? AND status='DELIVERED' FOR UPDATE", orderId, userId),
                msg("Bu hesaba ait teslim edilmiş bir sipariş seçin.", "Choose a delivered order from this account."));
        Database.require(!Database.exists(c, "SELECT coupon_id FROM coupons WHERE source_order=?", orderId), msg("Bu hak kullanılmış.", "This order's draw has already been claimed."));
        CouponKind kind = new SecureRandom().nextBoolean() ? CouponKind.PERCENT : CouponKind.FIXED;
        Reward reward = kind == CouponKind.PERCENT ? new Reward(kind, 10, 250) : new Reward(kind, 50, 400);
        Database.update(c, "INSERT INTO coupons(user_id,source_order,kind,amount,min_goods) VALUES (?,?,?,?,?)",
                userId, orderId, kind.name(), reward.amount(), reward.minimum());
        return reward;
    }
    /** Calculates the coupon discount, capped at the purchase amount.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @param couponId Coupon ID, or zero to check out without a coupon.
     * @param goods Merchandise total including tax.
     * @param lock Whether to lock the rows for checkout.
     * @return the discount amount, capped at the merchandise total
     * @throws SQLException If the database operation fails.
     */
    public static BigDecimal discount(Connection c, int userId, int couponId, BigDecimal goods, boolean lock) throws SQLException {
        if (couponId == 0) return BigDecimal.ZERO.setScale(2);
        String sql = "SELECT kind,amount,min_goods FROM coupons WHERE coupon_id=? AND user_id=? AND used_order IS NULL" + (lock ? " FOR UPDATE" : "");
        try (PreparedStatement ps = Database.prepare(c, sql, couponId, userId); ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Kupon bulunamadı, kullanılmış veya başka hesaba ait.", "Coupon not found, already used or owned by another account."));
            Database.require(goods.compareTo(rows.getBigDecimal("min_goods")) >= 0, msg("Kupon için sepet tutarı yetersiz.", "Cart total is below the coupon minimum."));
            return CouponKind.valueOf(rows.getString("kind")).discount(goods, rows.getBigDecimal("amount"));
        }
    }
}
