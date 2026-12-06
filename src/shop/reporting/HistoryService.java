package shop.reporting;

import java.sql.*;
import static shop.ui.Language.msg;
import static shop.ui.Language.term;
import shop.catalog.CatalogService;
import shop.db.Database;

/** Reads historical order details for the buyer or seller. */
public class HistoryService {
    /** Prevents instantiation of this utility class. */
    private HistoryService() {}

    /** Prints one summary per purchase, newest first.
     * @return order numbers available to this buyer
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @throws SQLException If the database operation fails.
     */
    public static java.util.Set<Integer> purchases(Connection c, int userId) throws SQLException {
        var ids = new java.util.HashSet<Integer>();
        var table = new shop.app.ConsoleTable(msg("Sipariş No", "Order No."), msg("Tarih", "Date"),
                msg("Ürünler", "Products"), msg("Durum", "Status"), msg("Toplam TL", "Total TL"));
        String sql = "SELECT o.order_id,o.created_at,o.status,o.total,"
                + msg("i.name", "COALESCE(i.name_en,i.name)")
                + " FROM orders o LEFT JOIN order_items i ON i.order_id=o.order_id"
                + " WHERE o.buyer_id=? ORDER BY o.order_id DESC,i.product_id";
        try (var ps = Database.prepare(c, sql, userId); var rows = ps.executeQuery()) {
            boolean more = rows.next();
            while (more) {
                int order = rows.getInt(1);
                var date = rows.getDate(2);
                String status = term(rows.getString(3));
                var total = rows.getBigDecimal(4);
                var names = new java.util.StringJoiner(", ");
                int products = 0;
                do {
                    String name = rows.getString(5);
                    if (name != null) {
                        products++;
                        if (products <= 2) {
                            int length = name.codePointCount(0, name.length());
                            names.add(length <= 24 ? name : name.substring(0, name.offsetByCodePoints(0, 23)) + "…");
                        }
                    }
                    more = rows.next();
                } while (more && rows.getInt(1) == order);
                String preview = products == 0 ? "—" : names.toString();
                if (products > 2) preview += " (+" + (products - 2) + ")";
                ids.add(order);
                table.add(order, date, preview, status, total);
            }
        }
        table.print();
        return ids;
    }

    /** Displays one receipt belonging to the authenticated buyer.
     * @param c database connection
     * @param buyerId authenticated buyer
     * @param orderId selected order number
     * @throws SQLException if the query fails
     */
    public static void purchaseDetails(Connection c, int buyerId, int orderId) throws SQLException {
        history(c, buyerId, orderId);
    }
    /** Shows the seller's own order lines.
     * @param c JDBC connection for the operation.
     * @param sellerId Seller account ID.
     * @throws SQLException If the database operation fails.
     */
    public static void sales(Connection c, int sellerId) throws SQLException {
        CatalogService.requireSeller(c, sellerId);
        history(c, sellerId, null);
    }

    /** Displays orders grouped by receipt for the buyer or seller.
     * @param c database connection
     * @param id account or record ID
     * @param orderId selected purchase, or null for seller history
     * @throws SQLException if the database operation fails
     */
    private static void history(Connection c, int id, Integer orderId) throws SQLException {
        boolean selling = orderId == null;
        String sql = "SELECT o.order_id,o.created_at,o.payment,o.status,o.net,o.tax,o.discount,o.shipping,o.total,"
                + "i.product_id," + msg("i.name", "COALESCE(i.name_en,i.name)") + ",i.quantity,i.price,i.vat "
                + "FROM orders o JOIN order_items i ON o.order_id=i.order_id WHERE "
                + (selling ? "i.seller_id=?" : "o.buyer_id=? AND o.order_id=?") + " ORDER BY o.order_id DESC,i.product_id";
        Object[] parameters = selling ? new Object[]{id} : new Object[]{id, orderId};
        try (var ps = Database.prepare(c, sql, parameters); var rows = ps.executeQuery()) {
            boolean more = rows.next();
            if (!more) System.out.println(msg("Kayıt yok.", "No records."));
            while (more) {
                int order = rows.getInt(1);
                System.out.printf("%n%s #%d · %s · %s · %s%n", msg("Sipariş", "Order"), order, rows.getTimestamp(2),
                        term(rows.getString(3)), term(rows.getString(4)));
                var totals = shop.app.ConsoleTable.totals(rows.getBigDecimal(5), rows.getBigDecimal(6),
                        rows.getBigDecimal(7), rows.getBigDecimal(8), rows.getBigDecimal(9));
                var table = new shop.app.ConsoleTable("ID", msg("Ürün", "Product"), msg("Adet", "Qty"), msg("Birim net TL", "Unit net TL"), msg("KDV %", "VAT %"));
                java.math.BigDecimal sellerTotal = java.math.BigDecimal.ZERO;
                do {
                    var net = rows.getBigDecimal(13).multiply(java.math.BigDecimal.valueOf(rows.getInt(12)));
                    sellerTotal = sellerTotal.add(net).add(net.multiply(rows.getBigDecimal(14)).movePointLeft(2).setScale(2, java.math.RoundingMode.HALF_UP));
                    table.add(rows.getInt(10), rows.getString(11), rows.getInt(12), rows.getBigDecimal(13), rows.getBigDecimal(14));
                    more = rows.next();
                } while (more && rows.getInt(1) == order);
                table.print();
                if (selling) System.out.println(msg("Mağaza ara toplamı (KDV dahil): ", "Store subtotal (including VAT): ") + sellerTotal + " TL");
                else totals.print();
            }
        }
    }
}
