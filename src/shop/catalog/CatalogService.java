package shop.catalog;

import static shop.ui.Language.msg;

import java.sql.*;
import java.math.BigDecimal;
import java.util.*;
import shop.db.Database;

/** Provides catalog queries and enforces product ownership rules. */
public class CatalogService {
    /** Prevents instantiation of this utility class. */
    private CatalogService() {}

    /** Searches active products from approved sellers using the supported sort fields.
     * @param c JDBC connection for the operation.
     * @param query Text to search for in the product name.
     * @param field Selected sort field.
     * @param descending Whether to sort in descending order.
     * @return matching products in the requested order
     * @throws SQLException If the database operation fails.
     */
    public static List<Product> search(Connection c, String query, int field, boolean descending) throws SQLException {
        return search(c, query, field, descending, null);
    }

    /** Seller account and display name used by the catalog's store filter.
     * @param id account or record ID
     * @param name display name
     * @param username seller username
     */
    public record Store(int id, String name, String username) {}

    /** Lists approved stores with active products in selection order.
     * @param c database connection
     * @return stores available for selection
     * @throws SQLException if the database operation fails
     */
    public static List<Store> stores(Connection c) throws SQLException {
        String sql = "SELECT u.user_id,COALESCE(u.store_name,u.username) AS store_name,u.username FROM users u "
                + "WHERE u.role='Seller' AND u.seller_status='APPROVED' "
                + "AND EXISTS (SELECT 1 FROM products p WHERE p.seller_id=u.user_id AND p.active) "
                + "ORDER BY store_name,u.user_id";
        List<Store> stores = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rows = ps.executeQuery()) {
            while (rows.next()) stores.add(new Store(rows.getInt(1), rows.getString(2), rows.getString(3)));
        }
        return stores;
    }

    /** Searches and sorts products in the selected store. A null store includes all stores.
     * @param c database connection
     * @param descending true for descending order
     * @param field sort field
     * @param query product name search text
     * @param store selected store, or null for all stores
     * @return matching catalog entries in the requested order
     * @throws SQLException if the database operation fails
     */
    public static List<Product> search(Connection c, String query, int field, boolean descending, Store store) throws SQLException {
        return search(c, query, field, descending, store, null);
    }

    /** Searches the catalog using the selected category and store filters.
     * @param c database connection
     * @param category product category
     * @param descending true for descending order
     * @param field sort field
     * @param query product name search text
     * @param store selected store, or null for all stores
     * @return matching catalog entries in the requested order
     * @throws SQLException if the database operation fails
     */
    public static List<Product> search(Connection c, String query, int field, boolean descending, Store store, Category category) throws SQLException {
        String column = switch (field) {
            case 1 -> msg("p.name", "COALESCE(p.name_en,p.name)");
            case 2 -> "ROUND(p.price*(1+p.vat/100),2)";
            case 3 -> "r.rating";
            default -> throw new IllegalArgumentException(msg("Geçerli sıralama alanını seçin.", "Choose a valid sort field."));
        };
        String sql = "SELECT COALESCE(u.store_name,u.username) AS store_name,p.*,r.rating FROM products p LEFT JOIN (SELECT product_id,ROUND(AVG(score),2) rating FROM ratings GROUP BY product_id) r ON r.product_id=p.product_id JOIN users u ON u.user_id=p.seller_id "
                + "WHERE p.active AND u.role='Seller' AND u.seller_status='APPROVED' AND (LOCATE(?,p.name)>0 OR LOCATE(?,p.name_en)>0) "
                + (store == null ? "" : "AND p.seller_id=? ")
                + (category == null ? "" : "AND p.category=? ")
                + "ORDER BY " + (field == 3 ? "r.rating IS NULL, " : "") + column + (descending ? " DESC" : " ASC") + ", p.product_id";
        List<Product> products = new ArrayList<>();
        List<Object> params = new ArrayList<>(List.of(query, query));
        if (store != null) params.add(store.id());
        if (category != null) params.add(category.label());
        try (PreparedStatement ps = Database.prepare(c, sql, params.toArray()); ResultSet rows = ps.executeQuery()) {
            while (rows.next()) {
                products.add(new Product(rows.getInt("product_id"), rows.getString("store_name"), msg(rows.getString("name"), Objects.requireNonNullElse(rows.getString("name_en"), rows.getString("name"))),
                        rows.getString("category"), rows.getString("product_condition"), rows.getBigDecimal("price"),
                        rows.getBigDecimal("vat"), rows.getInt("stock"), rows.getBigDecimal("rating")));
            }
        }
        return products;
    }

    /** Checks selling permission while holding a lock on the account.
     * @param c JDBC connection for the operation.
     * @param sellerId Seller account ID.
     * @throws SQLException If the database operation fails.
     */
    public static void requireSeller(Connection c, int sellerId) throws SQLException {
        Database.require(Database.exists(c, "SELECT user_id FROM users WHERE user_id=? AND role='Seller' AND seller_status='APPROVED' FOR UPDATE", sellerId),
                msg("Onaylı satıcı yetkisi gerekli.", "Approved seller access required."));
    }
    /** Product values shown when the edit form opens.
     * @param id product ID
     * @param name product name
     * @param category product category
     * @param condition new or second-hand condition
     * @param price net price
     * @param vat VAT rate
     * @param stock stock shown to the user
     * @param nameEn English product name
     */
    public record EditSnapshot(int id, String name, String nameEn, String category, String condition,
                               BigDecimal price, BigDecimal vat, int stock) {}

    /** Reads the seller's active product selected for editing.
     * @param c connection for the operation
     * @param sellerId product owner
     * @param id product ID
     * @return current values to display in the form
     * @throws SQLException if the query fails
     */
    public static EditSnapshot forEdit(Connection c, int sellerId, int id) throws SQLException {
        String sql = "SELECT name,category,product_condition,price,vat,stock,name_en FROM products WHERE seller_id=? AND product_id=? AND active";
        try (PreparedStatement ps = Database.prepare(c, sql, sellerId, id); ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Kendi aktif ürününüzü seçin.", "Select one of your active products."));
            return new EditSnapshot(id, rows.getString(1), rows.getString(7), rows.getString(2), rows.getString(3),
                    rows.getBigDecimal(4), rows.getBigDecimal(5), rows.getInt(6));
        }
    }

    /** Saves the changes if the original values still match the database.
     * @param c JDBC connection for the operation.
     * @param sellerId Seller account ID.
     * @param shown product shown in the form, or null when adding a product
     * @param name Product name.
     * @param category Product category.
     * @param condition Whether the product is new or second-hand.
     * @param price Net unit price.
     * @param vat VAT rate as a percentage.
     * @param stock Number of units in stock.
     * @throws SQLException If the database operation fails.
     */
    public static void save(Connection c, int sellerId, EditSnapshot shown, String name, Category category, String condition,
                            BigDecimal price, BigDecimal vat, int stock) throws SQLException {
        String english = shown != null && name.equals(shown.name()) && shown.nameEn() != null ? shown.nameEn() : name;
        save(c, sellerId, shown, name, english, category, condition, price, vat, stock);
    }

    /** Saves Turkish and English product names. A single supplied name is used for both languages.
     * @param c database connection
     * @param category product category
     * @param condition stored product condition
     * @param name display name
     * @param nameEn English product name
     * @param price net unit price
     * @param sellerId seller account ID
     * @param shown snapshot shown to the seller, or null for a new product
     * @param stock available units
     * @param vat VAT percentage
     * @throws SQLException if the database operation fails
     */
    public static void save(Connection c, int sellerId, EditSnapshot shown, String name, String nameEn,
                            Category category, String condition, BigDecimal price, BigDecimal vat, int stock) throws SQLException {
        requireSeller(c, sellerId);
        name = name.strip();
        nameEn = nameEn.strip();
        if (name.isEmpty()) name = nameEn;
        if (nameEn.isEmpty()) nameEn = name;
        Database.require(!name.isEmpty() && name.length() <= 100 && nameEn.length() <= 100, msg("Ürün adı 1–100 karakter olmalı.", "Product names must be 1–100 characters."));
        ProductCondition.from(condition);
        Database.require(price.signum() > 0 && price.scale() <= 2 && price.compareTo(new BigDecimal("9999999999.99")) <= 0,
                msg("Pozitif, en fazla iki ondalıklı fiyat girin.", "Enter a positive price with up to two decimal places."));
        Database.require(vat.signum() >= 0 && vat.compareTo(new BigDecimal("100")) <= 0 && vat.scale() <= 2 && stock >= 0,
                msg("VAT 0–100 arasında, stok sıfır veya üzeri olmalı.", "VAT must be between 0 and 100 and stock cannot be negative."));
        if (shown == null) {
            Database.update(c, "INSERT INTO products(name,name_en,category,product_condition,price,vat,stock,seller_id) VALUES (?,?,?,?,?,?,?,?)",
                    name, nameEn, category.label(), condition, price, vat, stock, sellerId);
        } else {
            int count = Database.update(c, "UPDATE products SET name=?,name_en=?,category=?,product_condition=?,price=?,vat=?,stock=? "
                    + "WHERE seller_id=? AND product_id=? AND active AND BINARY name=BINARY ? AND BINARY name_en <=> BINARY ? AND category=? "
                    + "AND product_condition=? AND price=? AND vat=? AND stock=?",
                    name, nameEn, category.label(), condition, price, vat, stock, sellerId, shown.id(),
                    shown.name(), shown.nameEn(), shown.category(), shown.condition(), shown.price(), shown.vat(), shown.stock());
            if (count != 1) {
                EditSnapshot latest = forEdit(c, sellerId, shown.id());
                throw new IllegalArgumentException(msg("Ürün değişti. Güncel stok: ", "The product has changed. Current stock: ") + latest.stock()
                        + msg(". Ürünü yeniden açıp değişikliklerinizi kontrol edin.", ". Reopen the product and review your changes."));
            }
        }
    }
    /** Withdraws the product from sale and preserves its order history.
     * @param c JDBC connection for the operation.
     * @param sellerId Seller account ID.
     * @param productId Product ID.
     * @throws SQLException If the database operation fails.
     */
    public static void removeProduct(Connection c, int sellerId, int productId) throws SQLException {
        requireSeller(c, sellerId);
        int count = Database.update(c, "UPDATE products SET active=FALSE WHERE seller_id=? AND product_id=? AND active", sellerId, productId);
        Database.require(count == 1, msg("Kendi aktif ürününüzü seçin.", "Select one of your active products."));
    }
}
