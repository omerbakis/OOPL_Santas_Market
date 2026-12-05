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

    /** Seller account and display name used by the catalog's store filter. */
    public record Store(int id, String name, String username) {}

    /** Lists approved stores with active products in selection order. */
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

    /** Searches and sorts products in the selected store. A null store includes all stores. */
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
            default -> throw new IllegalArgumentException(msg("Geçerli sıralama alanını seçin.", "Choose a valid sort field."));
        };
        String sql = "SELECT COALESCE(u.store_name,u.username) AS store_name,p.* FROM products p JOIN users u ON u.user_id=p.seller_id "
                + "WHERE p.active AND u.role='Seller' AND u.seller_status='APPROVED' AND (LOCATE(?,p.name)>0 OR LOCATE(?,p.name_en)>0) "
                + (store == null ? "" : "AND p.seller_id=? ")
                + (category == null ? "" : "AND p.category=? ")
                + "ORDER BY " + column + (descending ? " DESC" : " ASC") + ", p.product_id";
        List<Product> products = new ArrayList<>();
        List<Object> params = new ArrayList<>(List.of(query, query));
        if (store != null) params.add(store.id());
        if (category != null) params.add(category.label());
        try (PreparedStatement ps = Database.prepare(c, sql, params.toArray()); ResultSet rows = ps.executeQuery()) {
            while (rows.next()) {
                products.add(new Product(rows.getInt("product_id"), rows.getString("store_name"), msg(rows.getString("name"), Objects.requireNonNullElse(rows.getString("name_en"), rows.getString("name"))),
                        rows.getString("category"), rows.getString("product_condition"), rows.getBigDecimal("price"),
                        rows.getBigDecimal("vat"), rows.getInt("stock")));
            }
        }
        return products;
    }
}
