package shop.order;

import static shop.ui.Language.msg;

import java.sql.*;
import java.util.*;
import shop.db.Database;

/** Completes a cash-on-delivery order in the caller's transaction. */
public class OrderService {
    /** Prevents instantiation of this utility class. */
    private OrderService() {}

    /** Checks the confirmed cart against the locked cart and returns the new order ID.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @param preview Cart snapshot shown to the user.
     * @param accepted Checkout totals approved by the user.
     * @param couponId Coupon ID, or zero to check out without a coupon.
     * @return The new order ID.
     * @throws SQLException If the database operation fails.
     */
    public static int checkout(Connection c, int userId, List<CartItem> preview, CartService.Quote accepted, int couponId) throws SQLException {
        Database.require(!c.getAutoCommit(), msg("Ödeme için transaction gerekli.", "Checkout requires a transaction."));
        CartService.lockCart(c, userId);
        List<CartItem> lines = CartService.items(c, userId, true);
        Database.require(!lines.isEmpty(), msg("Sepet boş.", "Cart is empty."));
        CartService.Quote base = CartService.quote(lines);
        var discount = CouponService.discount(c, userId, couponId, base.net().add(base.tax()), true);
        CartService.Quote quote = CartService.quote(lines, discount);
        Database.require(lines.size() == preview.size() && quote.equals(accepted), msg("Sepet veya fiyat değişti. Tekrar inceleyip onaylayın.", "The cart or price has changed. Review and confirm again."));
        for (int i = 0; i < lines.size(); i++) {
            CartItem line = lines.get(i);
            Database.require(line.samePurchase(preview.get(i)), msg("Sepet değişti. Tekrar onaylayın.", "The cart has changed. Please confirm again."));
            Database.require(line.available() && line.stock() >= line.quantity(), msg("Satışta olmayan ürün veya yetersiz stok: ", "Product unavailable or insufficient stock: ") + line.name());
        }
        Database.update(c, "INSERT INTO orders(buyer_id,net,tax,shipping,discount,total) VALUES (?,?,?,?,?,?)",
                userId, quote.net(), quote.tax(), quote.shipping(), quote.discount(), quote.total());
        int orderId;
        try (Statement st = c.createStatement(); ResultSet rows = st.executeQuery("SELECT LAST_INSERT_ID()")) {
            rows.next();
            orderId = rows.getInt(1);
        }
        for (CartItem line : lines) {
            int changed = Database.update(c, "UPDATE products SET stock=stock-? WHERE product_id=? AND stock>=? AND active",
                    line.quantity(), line.productId(), line.quantity());
            Database.require(changed == 1, msg("Stok değişti.", "Stock has changed."));
            Database.update(c, "INSERT INTO order_items(order_id,product_id,seller_id,name,name_en,quantity,price,vat) "
                    + "SELECT ?,product_id,seller_id,name,name_en,?,?,? FROM products WHERE product_id=?",
                    orderId, line.quantity(), line.price(), line.vat(), line.productId());
        }
        if (couponId != 0) {
            int count = Database.update(c, "UPDATE coupons SET used_order=? WHERE coupon_id=? AND user_id=? AND used_order IS NULL", orderId, couponId, userId);
            Database.require(count == 1, msg("Kupon artık kullanılamıyor.", "This coupon is no longer available."));
        }
        Database.update(c, "DELETE FROM cart_items WHERE user_id=?", userId);
        return orderId;
    }
}
