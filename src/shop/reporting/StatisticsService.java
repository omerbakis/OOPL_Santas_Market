package shop.reporting;

import static shop.ui.Language.msg;

import java.sql.*;
import shop.app.ConsoleTable;
import shop.db.Database;
import shop.admin.SellerApplicationService;
import shop.catalog.CatalogService;

/** Calculates statistics for individual sellers and the entire shop. */
public class StatisticsService {
    /** Prevents instantiation of this utility class. */
    private StatisticsService() {}

    /** Aggregates a seller's order lines and counts each order once.
     * @param c JDBC connection for the operation.
     * @param sellerId Seller account ID.
     * @throws SQLException If the database operation fails.
     */
    public static void forSeller(Connection c, int sellerId) throws SQLException {
        CatalogService.requireSeller(c, sellerId);
        Database.table(c, "SELECT COALESCE(SUM(quantity),0) AS satilan_adet,COUNT(DISTINCT order_id) AS siparis FROM order_items WHERE seller_id=?", sellerId);
        Database.table(c, "SELECT COALESCE(SUM(quantity*price),0) AS net,"
                + "COALESCE(SUM(quantity*price+ROUND(quantity*price*vat/100,2)),0) AS gross FROM order_items WHERE seller_id=?", sellerId);
        Database.table(c, "SELECT i.product_id," + shop.ui.Language.msg("p.name", "COALESCE(p.name_en,p.name)") + " AS name,SUM(i.quantity) AS adet FROM order_items i JOIN products p ON p.product_id=i.product_id "
                + "WHERE i.seller_id=? GROUP BY i.product_id,p.name,p.name_en ORDER BY adet DESC,i.product_id LIMIT 1", sellerId);
    }
    /** Reports delivered sales, leading products and the current shop status.
     * @param c reporting connection
     * @param adminId administrator requesting the report
     * @throws SQLException if a report query fails
     */
    public static void forAdmin(Connection c, int adminId) throws SQLException {
        SellerApplicationService.requireAdmin(c, adminId);
        System.out.println(msg("Satış özeti", "Sales summary"));
        String sales = "SELECT COUNT(*), COALESCE(SUM(item_totals.units),0), COALESCE(SUM(o.total),0.00), "
                + "COALESCE(ROUND(AVG(o.total),2),0.00) FROM orders o "
                + "LEFT JOIN (SELECT order_id, SUM(quantity) AS units FROM order_items GROUP BY order_id) item_totals "
                + "ON item_totals.order_id=o.order_id WHERE o.status='DELIVERED'";
        try (PreparedStatement ps = c.prepareStatement(sales); ResultSet r = ps.executeQuery()) {
            r.next();
            ConsoleTable table = new ConsoleTable(msg("Gösterge", "Metric"), msg("Değer", "Value"));
            table.add(msg("Teslim edilen sipariş", "Delivered orders"), r.getLong(1));
            table.add(msg("Satılan ürün adedi", "Units sold"), r.getLong(2));
            table.add(msg("Toplam tahsilat (TL)", "Total collected (TL)"), r.getBigDecimal(3));
            table.add(msg("Sipariş başına ortalama ödeme (TL)", "Average payment per order (TL)"), r.getBigDecimal(4));
            table.print();
        }

        System.out.println();
        System.out.println(msg("En çok satan 5 ürün", "Top 5 products by units sold"));
        String ranking = "SELECT " + msg("p.name", "COALESCE(NULLIF(p.name_en,''),p.name)")
                + ", COALESCE(NULLIF(u.store_name,''),u.username), best.units FROM "
                + "(SELECT i.product_id, i.seller_id, SUM(i.quantity) AS units FROM order_items i "
                + "JOIN orders o ON o.order_id=i.order_id WHERE o.status='DELIVERED' "
                + "GROUP BY i.product_id,i.seller_id) best JOIN products p ON p.product_id=best.product_id "
                + "JOIN users u ON u.user_id=best.seller_id ORDER BY best.units DESC,best.product_id,best.seller_id LIMIT 5";
        try (PreparedStatement ps = c.prepareStatement(ranking); ResultSet r = ps.executeQuery()) {
            if (r.next()) {
                ConsoleTable table = new ConsoleTable(msg("Ürün", "Product"), msg("Mağaza", "Store"), msg("Satılan adet", "Units sold"));
                do {
                    table.add(r.getString(1), r.getString(2), r.getLong(3));
                } while (r.next());
                table.print();
            } else {
                System.out.println(msg("Henüz satış yok.", "No sales yet."));
            }
        }

        System.out.println();
        System.out.println(msg("Mağaza durumu", "Shop status"));
        String status = "SELECT COUNT(*), COUNT(CASE WHEN role='Seller' AND seller_status='APPROVED' THEN 1 END), "
                + "COUNT(CASE WHEN seller_status='PENDING' THEN 1 END), "
                + "(SELECT COUNT(*) FROM products WHERE active=1 AND stock=0) FROM users";
        try (PreparedStatement ps = c.prepareStatement(status); ResultSet r = ps.executeQuery()) {
            r.next();
            ConsoleTable table = new ConsoleTable(msg("Gösterge", "Metric"), msg("Değer", "Value"));
            table.add(msg("Toplam kullanıcı", "Total users"), r.getLong(1));
            table.add(msg("Onaylı satıcı", "Approved sellers"), r.getLong(2));
            table.add(msg("Bekleyen satıcı başvurusu", "Pending seller applications"), r.getLong(3));
            table.add(msg("Stoku tükenen aktif ürün", "Active products out of stock"), r.getLong(4));
            table.print();
        }
    }
}
