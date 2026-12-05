package shop.db;

import static shop.ui.Language.msg;
import static shop.ui.Language.term;

import java.sql.*;
import java.util.Properties;

/** Opens MySQL connections and provides parameterized JDBC operations. */
public final class Database {
    /** Prevents instantiation of this utility class. */
    private Database() {}

    /** Opens a database connection that reads committed data.
     * @return an open connection using read-committed isolation
     * @throws SQLException If the database operation fails.
     */
    public static Connection open() throws SQLException {
        String url = System.getenv().getOrDefault("SHOP_DB_URL", "jdbc:mysql://localhost:3306/cmpe343_shop");
        Properties settings = new Properties();
        settings.setProperty("user", "myuser");
        settings.setProperty("password", System.getenv().getOrDefault("SHOP_DB_PASSWORD", "1234"));
        // Connector/J expects timeouts in milliseconds.
        settings.setProperty("connectTimeout", "5000");
        settings.setProperty("socketTimeout", "10000");
        Connection c = DriverManager.getConnection(url, settings);
        try {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            return c;
        } catch (SQLException error) {
            try { c.close(); } catch (SQLException cleanup) { error.addSuppressed(cleanup); }
            throw error;
        }
    }

    /** Binds values in order to a prepared statement using application-defined SQL.
     * @param c JDBC connection for the operation.
     * @param sql SQL statement defined by the application.
     * @param values Values to bind to the query placeholders.
     * @return the prepared statement with its parameters bound
     * @throws SQLException If the database operation fails.
     */
    public static PreparedStatement prepare(Connection c, String sql, Object... values) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) {
            ps.setObject(i + 1, values[i]);
        }
        return ps;
    }

    /** Executes an update and returns the number of affected rows.
     * @param c JDBC connection for the operation.
     * @param sql SQL statement defined by the application.
     * @param values Values to bind to the query placeholders.
     * @return The number of affected rows.
     * @throws SQLException If the database operation fails.
     */
    public static int update(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, values)) {
            return ps.executeUpdate();
        }
    }

    /** Checks whether the query returns at least one row.
     * @param c JDBC connection for the operation.
     * @param sql SQL statement defined by the application.
     * @param values Values to bind to the query placeholders.
     * @return true if the query returns a row
     * @throws SQLException If the database operation fails.
     */
    public static boolean exists(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, values); ResultSet rows = ps.executeQuery()) {
            return rows.next();
        }
    }

    /** Raises a user-facing error when a business rule fails.
     * @param valid Condition that must hold.
     * @param message Message to display to the user.
     */
    public static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    /** Displays the query's column headings and rows in a read-only terminal table.
     * @param c JDBC connection for the operation.
     * @param sql SQL statement defined by the application.
     * @param values Values to bind to the query placeholders.
     * @throws SQLException If the database operation fails.
     */
    public static void table(Connection c, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, values); ResultSet rows = ps.executeQuery()) {
            ResultSetMetaData meta = rows.getMetaData();
            int columns = meta.getColumnCount();
            String[] headers = new String[columns];
            for (int i = 0; i < columns; i++) headers[i] = columnTitle(meta.getColumnLabel(i + 1));
            var table = new shop.app.ConsoleTable(headers);
            while (rows.next()) {
                Object[] cells = new Object[columns];
                for (int i = 0; i < columns; i++) {
                    String label = meta.getColumnLabel(i + 1);
                    cells[i] = switch (label) {
                        case "role", "seller_status", "payment", "status", "kind", "Tür", "category" ->
                            rows.getString(i + 1) == null ? null : term(rows.getString(i + 1));
                        case "active", "Aktif" -> rows.getBoolean(i + 1) ? msg("Evet", "Yes") : msg("Hayır", "No");
                        default -> rows.getObject(i + 1);
                    };
                }
                table.add(cells);
            }
            table.print();
        }
    }
    /** Localizes a result column heading.
     * @param label SQL result column label
     * @return column heading in the selected language
     */
    private static String columnTitle(String label) {
        return switch (label) {
            case "user_id" -> msg("Kullanıcı ID", "User ID");
            case "username" -> msg("Kullanıcı adı", "Username");
            case "name" -> msg("Ad", "Name");
            case "surname" -> msg("Soyad", "Last name");
            case "role" -> msg("Rol", "Role");
            case "seller_status" -> msg("Başvuru", "Application");
            case "product_id" -> msg("Ürün ID", "Product ID");
            case "store_name" -> msg("Mağaza", "Store");
            case "seller_id" -> msg("Satıcı ID", "Seller ID");
            case "category" -> msg("Kategori", "Category");
            case "price" -> msg("Fiyat", "Price");
            case "vat" -> msg("KDV %", "VAT %");
            case "stock" -> msg("Stok", "Stock");
            case "active" -> msg("Aktif", "Active");
            case "order_id" -> msg("Sipariş ID", "Order ID");
            case "created_at" -> msg("Tarih", "Date");
            case "payment" -> msg("Ödeme", "Payment");
            case "status" -> msg("Durum", "Status");
            case "net" -> "Net";
            case "tax" -> msg("KDV", "VAT");
            case "discount" -> msg("İndirim", "Discount");
            case "shipping" -> msg("Kargo", "Shipping");
            case "gross" -> msg("KDV dahil ürün satışları", "Gross merchandise sales");
            case "total" -> msg("Toplam", "Total");
            case "quantity" -> msg("Adet", "Qty");
            case "coupon_id" -> msg("Kupon ID", "Coupon ID");
            case "kind" -> msg("Tür", "Type");
            case "min_goods" -> msg("Alt sınır TL", "Minimum TL");
            case "gross_unit" -> msg("KDV dahil TL", "Incl. VAT TL");
            case "amount" -> msg("Değer", "Value");
            case "source_order" -> msg("Kaynak sipariş", "Source order");
            case "used_order" -> msg("Kullanılan sipariş", "Redemption order");
            case "satilan_adet" -> msg("Satılan adet", "Units sold");
            case "siparis" -> msg("Sipariş", "Orders");
            case "adet" -> msg("Adet", "Units");
            case "kullanici" -> msg("Kullanıcılar", "Users");
            case "aktif_satici" -> msg("Aktif satıcılar", "Active sellers");
            case "teslim_edilen" -> msg("Teslim edilen", "Delivered");
            case "toplam_tahsilat" -> msg("Toplam tahsilat", "Total collected");
            case "Ürün" -> msg("Ürün", "Product");
            case "Fiyat" -> msg("Fiyat", "Price");
            case "Stok" -> msg("Stok", "Stock");
            case "Aktif" -> msg("Aktif", "Active");
            case "Ad" -> msg("Ad", "First name");
            case "Soyad" -> msg("Soyad", "Last name");
            case "Tür" -> msg("Tür", "Type");
            case "Değer" -> msg("Değer", "Value");
            default -> label;
        };
    }
}
