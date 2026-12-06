package shop.order;

import static shop.ui.Language.msg;

import java.sql.*;
import java.util.*;
import java.math.*;
import shop.db.Database;

/** Manages cart changes and calculates checkout totals. */
public class CartService {
    /** Prevents instantiation of this utility class. */
    private CartService() {}

    /** Minimum discounted merchandise total for free shipping. */
    private static final BigDecimal FREE_SHIPPING = new BigDecimal("500.00");

    /** Serializes cart changes for the same user.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @throws SQLException If the database operation fails.
     */
    public static void lockCart(Connection c, int userId) throws SQLException {
        Database.require(Database.exists(c, "SELECT user_id FROM users WHERE user_id=? FOR UPDATE", userId), msg("Hesap bulunamadı.", "Account not found."));
    }

    /** Increases the quantity in the product's cart line.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @param productId Product ID.
     * @param quantity Requested quantity.
     * @throws SQLException If the database operation fails.
     */
    public static void add(Connection c, int userId, int productId, int quantity) throws SQLException {
        Database.require(quantity > 0, msg("Adet pozitif olmalı.", "Quantity must be positive."));
        lockCart(c, userId);
        String sql = "SELECT p.stock,COALESCE(ci.quantity,0),p.seller_id FROM products p JOIN users u ON u.user_id=p.seller_id "
                + "LEFT JOIN cart_items ci ON ci.product_id=p.product_id AND ci.user_id=? "
                + "WHERE p.product_id=? AND p.active AND u.role='Seller' AND u.seller_status='APPROVED'";
        try (PreparedStatement ps = Database.prepare(c, sql, userId, productId); ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Ürün satışta değil.", "This product is unavailable."));
            Database.require(rows.getInt(3) != userId, msg("Kendi ürününüzü satın alamazsınız.", "You cannot buy your own product."));
            Database.require((long) quantity + rows.getInt(2) <= rows.getInt(1), msg("Yeterli stok yok.", "Insufficient stock."));
        }
        Database.update(c, "INSERT INTO cart_items VALUES (?,?,?) ON DUPLICATE KEY UPDATE quantity=quantity+?",
                userId, productId, quantity, quantity);
    }

    /** Sets an existing cart line to the requested positive quantity.
     * @param c connection for the operation
     * @param userId cart owner
     * @param productId selected product
     * @param quantity new quantity
     * @throws SQLException if the query fails
     */
    public static void setQuantity(Connection c, int userId, int productId, int quantity) throws SQLException {
        Database.require(quantity > 0, msg("Adet pozitif olmalı.", "Quantity must be positive."));
        lockCart(c, userId);
        for (CartItem item : items(c, userId, true)) {
            if (item.productId() != productId) continue;
            Database.require(item.available() && item.stock() >= quantity, msg("Ürün satışa uygun değil veya stok yetersiz.", "Product unavailable or insufficient stock."));
            Database.update(c, "UPDATE cart_items SET quantity=? WHERE user_id=? AND product_id=?", quantity, userId, productId);
            return;
        }
        throw new IllegalArgumentException(msg("Bu ürün sepetinizde yok.", "This product is not in your cart."));
    }

    /** Subtracts the requested quantity and deletes the cart line when no units remain.
     * @param c connection for the operation
     * @param userId cart owner
     * @param productId selected product
     * @param quantity quantity to remove
     * @return quantity remaining in the cart
     * @throws SQLException if the query fails
     */
    public static int remove(Connection c, int userId, int productId, int quantity) throws SQLException {
        Database.require(quantity > 0, msg("Adet pozitif olmalı.", "Quantity must be positive."));
        lockCart(c, userId);
        int remaining;
        try (PreparedStatement ps = Database.prepare(c,
                "SELECT quantity FROM cart_items WHERE user_id=? AND product_id=? FOR UPDATE", userId, productId);
             ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Bu ürün sepetinizde yok.", "This product is not in your cart."));
            int current = rows.getInt(1);
            Database.require(quantity <= current, msg("Sepetteki adet yetersiz. Güncel adet: ", "Not enough in the cart. Current quantity: ") + current);
            remaining = current - quantity;
        }
        if (remaining == 0) {
            Database.update(c, "DELETE FROM cart_items WHERE user_id=? AND product_id=?", userId, productId);
        } else {
            Database.update(c, "UPDATE cart_items SET quantity=? WHERE user_id=? AND product_id=?", remaining, userId, productId);
        }
        return remaining;
    }

    /** Reads the cart in product ID order and locks the rows when requested for checkout.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @param lock Whether to lock the rows for checkout.
     * @return the cart lines in product ID order
     * @throws SQLException If the database operation fails.
     */
    public static List<CartItem> items(Connection c, int userId, boolean lock) throws SQLException {
        String sql = "SELECT p.*,ci.quantity,(ci.user_id<>p.seller_id AND p.active AND u.role='Seller' AND u.seller_status='APPROVED') AS available "
                + "FROM cart_items ci JOIN products p ON p.product_id=ci.product_id JOIN users u ON u.user_id=p.seller_id "
                + "WHERE ci.user_id=? ORDER BY p.product_id" + (lock ? " FOR UPDATE" : "");
        List<CartItem> lines = new ArrayList<>();
        try (PreparedStatement ps = Database.prepare(c, sql, userId); ResultSet rows = ps.executeQuery()) {
            while (rows.next()) lines.add(new CartItem(rows.getInt("product_id"), rows.getInt("seller_id"), msg(rows.getString("name"), Objects.requireNonNullElse(rows.getString("name_en"), rows.getString("name"))),
                    rows.getString("product_condition"), rows.getInt("quantity"), rows.getBigDecimal("price"), rows.getBigDecimal("vat"), rows.getInt("stock"), rows.getBoolean("available")));
        }
        return lines;
    }

    /** Groups the components of the checkout total.
     * @param net Amount before tax.
     * @param tax Calculated tax.
     * @param discount Coupon discount.
     * @param shipping Shipping charge.
     * @param total Final amount payable.
     */
    public record Quote(BigDecimal net, BigDecimal tax, BigDecimal discount, BigDecimal shipping, BigDecimal total) {
        /** Formats the receipt totals for display in the terminal.
         * @return the formatted checkout totals
         */
        @Override
        public String toString() {
            return "Net " + net + msg(" | KDV ", " | VAT ") + tax + msg(" | İndirim ", " | Discount ") + discount + msg(" | Kargo ", " | Shipping ") + shipping + msg(" | Toplam ", " | Total ") + total + " TL"
                    + System.lineSeparator() + shippingNote();
        }

        /** Returns the shipping threshold and remaining amount for this cart.
         * @return localized shipping guidance
         */
        public String shippingNote() {
            BigDecimal gap = FREE_SHIPPING.subtract(net.add(tax).subtract(discount));
            String note = gap.signum() <= 0 ? msg("Ücretsiz kargo.", "Free shipping.")
                    : msg("Ücretsiz kargo için ", "Add ") + gap + msg(" TL daha ekleyin.", " TL more for free shipping.");
            return msg("Ücretsiz kargo sınırı: ", "Free shipping threshold: ") + FREE_SHIPPING + " TL · " + note;
        }
    }

    /** Calculates the net amount, tax and shipping from the cart lines.
     * @param lines Cart lines to include in the calculation.
     * @return the checkout totals
     */
    public static Quote quote(List<CartItem> lines) {
        return quote(lines, BigDecimal.ZERO.setScale(2));
    }

    /** Applies the discount to the tax-inclusive subtotal before checking the free-shipping threshold.
     * @param lines Cart lines to include in the calculation.
     * @param discount Coupon discount.
     * @return the totals after applying the discount and shipping charge
     */
    public static Quote quote(List<CartItem> lines, BigDecimal discount) {
        BigDecimal net = BigDecimal.ZERO.setScale(2), tax = BigDecimal.ZERO.setScale(2);
        for (CartItem line : lines) {
            Database.require(line.problem().isEmpty(), line.name() + " · " + line.problem());
            net = net.add(line.net());
            tax = tax.add(line.tax());
        }
        BigDecimal goods = net.add(tax).subtract(discount);
        BigDecimal shipping = lines.isEmpty() || goods.compareTo(FREE_SHIPPING) >= 0
                ? BigDecimal.ZERO.setScale(2) : new BigDecimal("39.90");
        return new Quote(net, tax, discount, shipping, goods.add(shipping));
    }
}
