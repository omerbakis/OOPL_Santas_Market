package shop.app;

import static shop.ui.Language.msg;
import static shop.ui.Language.term;

import shop.account.*;
import shop.db.Database;
import java.sql.*;
import shop.order.*;

/** Handles terminal input for cart and checkout operations. */
final class CartScreen {
    /** Prevents instantiation of this utility class. */
    private CartScreen() {}

    /** Prompts for the product and quantity to add to the cart.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void add(ConsoleInput in, Connection c, User user) throws SQLException {
        String query = in.text(msg("Ürün ara (tümü için Enter, bitir: 0)", "Search (Enter for all, 0 to finish)"));
        while (!query.equals("0")) {
            String sql = "SELECT p.product_id," + msg("p.name", "COALESCE(p.name_en,p.name)")
                    + ",COALESCE(u.store_name,u.username),p.stock-COALESCE(ci.quantity,0) AS remaining,"
                    + "p.price,ROUND(p.price*(1+p.vat/100),2) FROM products p JOIN users u ON u.user_id=p.seller_id "
                    + "LEFT JOIN cart_items ci ON ci.product_id=p.product_id AND ci.user_id=? "
                    + "WHERE p.active AND p.stock>COALESCE(ci.quantity,0) AND p.seller_id<>? AND u.role='Seller' "
                    + "AND u.seller_status='APPROVED' AND (LOCATE(?,p.name)>0 OR LOCATE(?,p.name_en)>0) ORDER BY 2,p.product_id";
            var limits = new java.util.HashMap<Integer,Integer>();
            var table = new ConsoleTable("ID", msg("Ürün","Product"), msg("Mağaza","Store"), msg("Eklenebilir","Available"), "Net TL", msg("KDV dahil TL","Incl. VAT TL"));
            try (var ps = Database.prepare(c, sql, user.id(), user.id(), query, query); var rows = ps.executeQuery()) {
                while (rows.next()) {
                    limits.put(rows.getInt(1), rows.getInt(4));
                    table.add(rows.getInt(1), rows.getString(2), rows.getString(3), rows.getInt(4), rows.getBigDecimal(5), rows.getBigDecimal(6));
                }
            }
            if (limits.isEmpty()) System.out.println(msg("Uygun ürün yok.", "No available products."));
            else {
                table.print();
                int id = in.listed(msg("Ürün ID (0: bitir, Enter: yeniden ara)", "Product ID (0: finish, Enter: search again)"), limits.keySet(), -1, true);
                if (id == 0) return;
                if (id > 0) {
                    int count = in.range(msg("Eklenecek adet", "Quantity to add") + " (1–" + limits.get(id) + ")", 1, limits.get(id), null);
                    try {
                        CartService.add(c, user.id(), id, count);
                        int quantity;
                        try (var ps = Database.prepare(c, "SELECT quantity FROM cart_items WHERE user_id=? AND product_id=?", user.id(), id);
                             var row = ps.executeQuery()) {
                            row.next();
                            quantity = row.getInt(1);
                        }
                        c.commit();
                        System.out.println(msg("Sepete eklendi: ", "Added to cart: ") + count + msg(" · Sepette: ", " · In cart: ") + quantity);
                    } catch (IllegalArgumentException changed) {
                        c.rollback();
                        System.out.println(changed.getMessage());
                    }
                    continue;
                }
            }
            query = in.text(msg("Ürün ara (tümü için Enter, bitir: 0)", "Search (Enter for all, 0 to finish)"));
        }
    }

    /** Removes units until the user finishes.
     * @param in terminal input
     * @param c connection for cart edits
     * @param user cart owner
     * @throws SQLException if the query or transaction fails
     */
    static void remove(ConsoleInput in, Connection c, User user) throws SQLException {
        edit(in, c, user, true);
    }

    /** Updates quantities until the user finishes.
     * @param in terminal input
     * @param c connection for cart edits
     * @param user cart owner
     * @throws SQLException if the query or transaction fails
     */
    static void quantity(ConsoleInput in, Connection c, User user) throws SQLException {
        edit(in, c, user, false);
    }

    /** Refreshes the cart after each committed edit.
     * @param in terminal input
     * @param c connection for cart edits
     * @param user cart owner
     * @param removing whether to subtract units
     * @throws SQLException if the query or transaction fails
     */
    private static void edit(ConsoleInput in, Connection c, User user, boolean removing) throws SQLException {
        while (true) {
            var items = CartService.items(c, user.id(), false);
            if (items.isEmpty()) {
                System.out.println(msg("Sepetiniz boş.", "Your cart is empty."));
                return;
            }
            var table = new ConsoleTable("ID", msg("Ürün","Product"), msg("Adet","Qty"), msg("Stok","Stock"));
            var choices = new java.util.HashMap<Integer,CartItem>();
            for (var item : items) {
                choices.put(item.productId(), item);
                table.add(item.productId(), item.name(), item.quantity(), item.stock());
            }
            table.print();
            int id = in.listed(msg("Ürün ID (0: bitir)", "Product ID (0: finish)"), choices.keySet(), null, true);
            if (id == 0) return;
            var selected = choices.get(id);
            int max = removing ? selected.quantity() : selected.stock();
            if (!removing && (!selected.available() || max == 0)) {
                System.out.println(msg("Bu ürünü sepetten çıkarabilirsiniz.", "You can remove this unavailable product."));
                continue;
            }
            String prompt = removing ? msg("Çıkarılacak adet", "Quantity to remove") : msg("Yeni adet", "New quantity");
            int count = in.range(prompt + " (1–" + max + ")", 1, max, null);
            try {
                int remaining = count;
                if (removing) remaining = CartService.remove(c, user.id(), id, count);
                else CartService.setQuantity(c, user.id(), id, count);
                c.commit();
                System.out.println(selected.name() + msg(" · Sepette kalan: ", " · In cart: ") + remaining);
            } catch (IllegalArgumentException changed) {
                c.rollback();
                System.out.println(changed.getMessage());
            }
        }
    }

    /** Shows the signed-in user's cart.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void show(ConsoleInput in, Connection c, User user) throws SQLException {
        var items = CartService.items(c, user.id(), false);
        if (items.isEmpty()) {
            System.out.println(msg("Sepetiniz boş.", "Your cart is empty."));
            return;
        }
        ConsoleTable table = new ConsoleTable("ID", msg("Ürün", "Product"), msg("Adet", "Qty"), "Net TL", msg("KDV TL", "VAT TL"), msg("Satır toplamı TL","Line total TL"), msg("Durum", "Availability"));
        for (CartItem item : items) table.add(item.productId(), item.name(), item.quantity(), item.net(),
                item.tax(), item.net().add(item.tax()), item.problem().isEmpty() ? msg("Satışta", "Available") : item.problem());
        table.print();
        if (items.stream().allMatch(item -> item.problem().isEmpty())) printQuote(CartService.quote(items));
        else System.out.println(msg("Toplam için sorunlu ürünü çıkarın veya adedi düzeltin.", "Remove the unavailable item or adjust its quantity to see your total."));
    }

    /** Handles cash-on-delivery checkout for the signed-in user.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     * @return new order ID, or zero if the user declines
     */
    static int checkout(ConsoleInput in, Connection c, User user) throws SQLException {
        var lines = CartService.items(c, user.id(), false);
        Database.require(!lines.isEmpty(), msg("Sepet boş.", "Cart is empty."));
        var base = CartService.quote(lines);
        System.out.println(msg("Kullanılabilir kuponlar", "Available coupons"));
        var ids = new java.util.HashSet<Integer>();
        var goods = base.net().add(base.tax());
        boolean hasCoupons = false;
        var coupons = new ConsoleTable("ID", msg("Tür", "Type"), msg("Değer", "Value"), msg("Alt sınır TL","Minimum TL"), msg("Bu sepette","On this cart"));
        try (var ps = Database.prepare(c, "SELECT coupon_id,kind,amount,min_goods FROM coupons WHERE user_id=? AND used_order IS NULL ORDER BY coupon_id", user.id());
             var rows = ps.executeQuery()) {
            while (rows.next()) {
                var kind = CouponKind.valueOf(rows.getString(2));
                var amount = rows.getBigDecimal(3);
                hasCoupons = true;
                var minimum = rows.getBigDecimal(4);
                var gap = minimum.subtract(goods);
                if (gap.signum() <= 0) ids.add(rows.getInt(1));
                coupons.add(rows.getInt(1), term(kind.name()), amount, minimum, gap.signum() > 0 ? gap + msg(" TL eksik", " TL short") : kind.discount(goods, amount) + msg(" TL indirim"," TL off"));
            }
        }
        int couponId = 0;
        if (hasCoupons) coupons.print();
        if (ids.isEmpty()) System.out.println(msg("Kullanılabilir kupon yok.", "No available coupons."));
        else {
            couponId = in.listed(msg("Kullanılabilir kupon ID (kuponsuz: 0)", "Eligible coupon ID (0 for no coupon)"), ids, null, true);
        }
        var discount = CouponService.discount(c, user.id(), couponId, base.net().add(base.tax()), false);
        var quote = CartService.quote(lines, discount);
        ConsoleTable table = new ConsoleTable(msg("Ürün", "Product"), msg("Durum", "Condition"), msg("Adet", "Qty"), msg("Net birim TL", "Net unit TL"), msg("Satır toplamı TL","Line total TL"));
        for (CartItem line : lines) table.add(line.name(), term(line.condition()), line.quantity(), line.price(), line.net().add(line.tax()));
        table.print();
        printQuote(quote);
        if (in.confirm(msg("Kapıda ödeme ile satın al?", "Confirm purchase with cash on delivery?"))) {
            int order = OrderService.checkout(c, user.id(), lines, quote, couponId);
            in.receipt(msg("Sipariş #", "Order #") + order + msg(" | Kapıda ödeme | Teslim edildi", " | Cash on delivery | Delivered"));
            return order;
        }
        return 0;
    }

    /** Shows the user's coupons and eligible orders.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void coupons(ConsoleInput in, Connection c, User user) throws SQLException {
        CouponService.list(c, user.id());
    }

    /** Selects an eligible order for the signed-in user.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     * @return selected order ID or zero if no draw was requested
     */
    static int selectDrawOrder(ConsoleInput in, Connection c, User user) throws SQLException {
        var rights = CouponService.listRights(c, user.id());
        if (rights.isEmpty()) return 0;
        int id;
        if (rights.size() == 1) {
            id = rights.get(0);
            if (!in.confirm(msg("Çekiliş hakkı kullanılsın mı? #", "Use draw for order #") + id)) return 0;
        } else id = in.listed(msg("Sipariş ID", "Order ID"), rights, null, false);
        return id;
    }
    /** Displays the itemized checkout amounts and shipping qualification.
     * @param quote calculated cart totals and free-shipping information to display
     */
    private static void printQuote(CartService.Quote quote) {
        ConsoleTable.totals(quote.net(), quote.tax(), quote.discount(), quote.shipping(), quote.total()).print();
        System.out.println(quote.shippingNote());
    }
}
