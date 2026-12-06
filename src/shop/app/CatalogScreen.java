package shop.app;

import static shop.ui.Language.msg;
import static shop.ui.Language.term;

import shop.account.*;
import shop.db.Database;
import java.sql.*;
import shop.catalog.*;

/** Handles terminal input for catalog and inventory operations. */
final class CatalogScreen {
    /** Prevents instantiation of this utility class. */
    private CatalogScreen() {}

    /** Prompts for an optional store filter.
     * @param c database connection
     * @param in session input
     * @return selected store, or null for all stores
     * @throws SQLException if the database operation fails
     */
    private static CatalogService.Store selectStore(ConsoleInput in, Connection c) throws SQLException {
        var stores = CatalogService.stores(c);
        if (stores.isEmpty()) return null;
        var choices = new ConsoleTable("No", msg("Mağaza", "Store"), msg("Satıcı", "Seller"));
        for (int i = 0; i < stores.size(); i++) {
            var store = stores.get(i);
            choices.add(i + 1, store.name(), "@" + store.username());
        }
        choices.print();
        while (true) {
            String value = in.text(msg("Mağaza numarası (tümü için Enter)", "Store number (Enter for all)"));
            if (value.isEmpty()) return null;
            try {
                int number = Integer.parseInt(value);
                if (number >= 1 && number <= stores.size()) return stores.get(number - 1);
            } catch (NumberFormatException ignored) {
                // Use the same prompt for nonnumeric and out-of-range selections.
            }
            System.out.println(msg("Listeden bir numara seçin.", "Choose a number from the list."));
        }
    }

    /** Prompts for search criteria and displays matching catalog entries.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void browse(ConsoleInput in, Connection c, User user) throws SQLException {
        while (true) {
            String query = in.text(msg("Ürün adı (tümü için Enter)", "Product name (Enter for all)"));
            if (!query.isEmpty() && CatalogService.search(c, query, 1, false).isEmpty()) {
                System.out.println(msg("Bu adla ürün bulunamadı. Yeniden arayın veya tüm ürünler için Enter’a basın.",
                        "No products match this name. Search again or press Enter for all products."));
                continue;
            }
            var store = selectStore(in, c);
            int categoryNumber = in.listed(msg("Kategori: 1 Ev  2 Kırtasiye  3 Elektronik (tümü için Enter)", "Category: 1 Home  2 Office  3 Electronics (Enter for all)"), java.util.List.of(1, 2, 3), 0, false);
            Category category = categoryNumber == 0 ? null : Category.values()[categoryNumber - 1];
            int field = in.range(msg("Sırala: 1 Ad  2 KDV dahil fiyat  3 Puan", "Sort by: 1 Name  2 Price incl. VAT  3 Rating"), 1, 3, null);
            int direction = in.range(msg("1 Artan  2 Azalan", "1 Ascending  2 Descending"), 1, 2, null);
            var products = CatalogService.search(c, query, field, direction == 2, store, category);
            Terminal.page(msg("Ürün kataloğu", "Product catalog"));
            String sort = switch (field) {
                case 1 -> msg("Ad", "Name");
                case 2 -> msg("Fiyat", "Price");
                default -> msg("Puan", "Rating");
            };
            System.out.println((store == null ? msg("Tüm mağazalar", "All stores") : store.name()) + " · " + sort + " · " + (direction == 1 ? msg("Artan", "Ascending") : msg("Azalan", "Descending")));
            if (category != null) System.out.println(term(category.label()));
            if (!query.isEmpty()) System.out.println(msg("Arama: ", "Search: ") + query);
            if (products.isEmpty()) {
                System.out.println(msg("Eşleşen ürün yok.", "No matching products."));
                if (query.isEmpty() && store == null && category == null) return;
                continue;
            }
            ConsoleTable table = new ConsoleTable("ID", msg("Ürün", "Product"), msg("Kategori", "Category"), msg("Durum", "Condition"), "Net TL", msg("KDV %", "VAT %"), msg("KDV dahil TL","Incl. VAT TL"), msg("Stok", "Stock"), msg("Mağaza", "Store"), msg("Puan", "Rating"));
            for (Product product : products) table.add(product.catalogCells());
            table.print();
            return;
        }
    }

    /** Prompts the seller to add a product.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void create(ConsoleInput in, Connection c, User user) throws SQLException {
        saveProduct(in, c, user, null);
    }

    /** Lists the seller's products with their IDs.
     * @param c connection for the operation
     * @param user seller
     * @throws SQLException if the query fails
     */
    static void own(Connection c, User user) throws SQLException {
        Database.require(user.canSell(), msg("Satıcı yetkisi gerekli.", "Seller access required."));
        Database.table(c, "SELECT product_id AS ID," + msg("name", "COALESCE(name_en,name)") + " AS Ürün,price AS Net,ROUND(price*(1+vat/100),2) AS gross_unit,stock AS Stok,active AS Aktif FROM products WHERE seller_id=? ORDER BY product_id", user.id());
    }

    /** Reads an active product ID for the current seller.
     * @param in terminal input
     * @param c database connection
     * @param user current seller
     * @return active product ID or zero if none exist
     * @throws SQLException if the query or transaction fails
     */
    private static int ownedId(ConsoleInput in, Connection c, User user) throws SQLException {
        own(c, user);
        var ids = new java.util.ArrayList<Integer>();
        try (var ps = Database.prepare(c, "SELECT product_id FROM products WHERE seller_id=? AND active", user.id()); var rows = ps.executeQuery()) {
            while (rows.next()) ids.add(rows.getInt(1));
        }
        if (ids.isEmpty()) {
            System.out.println(msg("Satışta ürününüz yok.", "You have no active products."));
            return 0;
        }
        return in.listed(msg("Satıştaki ürün ID", "Active product ID"), ids, null, false);
    }

    /** Prompts the seller to update a product.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void edit(ConsoleInput in, Connection c, User user) throws SQLException {
        int id = ownedId(in, c, user);
        if (id == 0) return;
        var shown = CatalogService.forEdit(c, user.id(), id);
        System.out.printf(msg("%s · %s · %s · %s TL · KDV %s%% · Güncel stok: %d%n", "%s · %s · %s · %s TL · VAT %s%% · Current stock: %d%n"),
                shown.name() + " (TR) / " + java.util.Objects.requireNonNullElse(shown.nameEn(), shown.name()) + " (EN)", term(shown.category()), term(shown.condition()), shown.price(), shown.vat(), shown.stock());
        saveProduct(in, c, user, shown);
    }

    /** Prompts the seller to withdraw a product from sale.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void remove(ConsoleInput in, Connection c, User user) throws SQLException {
        int id = ownedId(in, c, user);
        if (id == 0) return;
        CatalogService.removeProduct(c, user.id(), id);
        in.receipt(msg("Ürün satıştan kaldırıldı.", "Product withdrawn."));
    }

    /** Prompts the user to rate a purchased product.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void rate(ConsoleInput in, Connection c, User user) throws SQLException {
        String sql = "SELECT i.product_id," + msg("i.name", "COALESCE(i.name_en,i.name)")
                + ",COALESCE(u.store_name,u.username),o.created_at,r.score FROM order_items i "
                + "JOIN orders o ON o.order_id=i.order_id JOIN users u ON u.user_id=i.seller_id "
                + "LEFT JOIN ratings r ON r.product_id=i.product_id AND r.user_id=o.buyer_id "
                + "WHERE o.buyer_id=? AND o.status='DELIVERED' ORDER BY o.order_id DESC,i.product_id";
        var ids = new java.util.HashSet<Integer>();
        var table = new ConsoleTable("ID", msg("Ürün", "Product"), msg("Mağaza", "Store"), msg("Son alış", "Last purchase"), msg("Puanınız", "Your rating"));
        try (var ps = Database.prepare(c, sql, user.id()); var rows = ps.executeQuery()) {
            while (rows.next()) if (ids.add(rows.getInt(1))) table.add(rows.getInt(1), rows.getString(2),
                    rows.getString(3), rows.getDate(4), java.util.Objects.toString(rows.getObject(5), "—"));
        }
        if (ids.isEmpty()) { System.out.println(msg("Puanlanabilecek alışverişiniz yok.", "No purchased products to rate.")); return; }
        table.print();
        int id = in.listed(msg("Satın alınan ürün ID", "Purchased product ID"), ids, null, false);
        RatingService.rateProduct(c, user.id(), id, in.range(msg("Puan 1–5", "Rating 1–5"), 1, 5, null));
        in.receipt(msg("Puan kaydedildi.", "Rating saved."));
    }

    /** Reads the fields shared by the product forms and saves the seller's changes.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @param shown Product shown when the form opened, or null for a new product.
     * @throws SQLException If the database operation fails.
     */
    private static void saveProduct(ConsoleInput in, Connection c, User user, CatalogService.EditSnapshot shown) throws SQLException {
        boolean editing = shown != null;
        System.out.println(editing ? msg("Enter mevcut değeri korur.", "Press Enter to keep a value.")
                : msg("En az bir ad girin. Tek ad iki dilde de gösterilir.", "Enter at least one name. A single name is shown in both languages."));
        String name = in.validated(msg("Türkçe ürün adı", "Turkish product name"), editing ? shown.name() : null,
                value -> value.length() <= 100, msg("En fazla 100 karakter girin.", "Use at most 100 characters."));
        String nameEn = in.validated(msg("İngilizce ürün adı", "English product name"), editing ? java.util.Objects.requireNonNullElse(shown.nameEn(), shown.name()) : null,
                value -> value.length() <= 100 && (!name.isEmpty() || !value.isEmpty()), msg("En az bir ürün adı girin (en çok 100 karakter).", "Supply at least one name (up to 100 characters)."));
        Database.require(!name.isEmpty() || !nameEn.isEmpty(), msg("En az bir ürün adı girin.", "Enter at least one product name."));
        Integer previousCategory = null;
        if (editing) for (Category cat : Category.values()) if (cat.label().equals(shown.category())) previousCategory = cat.ordinal() + 1;
        int cat = in.range(msg("Kategori: 1 Ev  2 Kırtasiye  3 Elektronik", "Category: 1 Home  2 Office  3 Electronics"), 1, 3, previousCategory);
        int condition = in.range(msg("Durum: 1 Yeni  2 İkinci el", "Condition: 1 New  2 Second-hand"),
                1, 2, editing ? ProductCondition.from(shown.condition()).ordinal() + 1 : null);
        CatalogService.save(c, user.id(), shown, name, nameEn, Category.values()[cat - 1], ProductCondition.values()[condition - 1].value,
                in.productAmount(msg("Net fiyat TL", "Net price TL"), editing ? shown.price() : null, false),
                in.productAmount(msg("KDV %", "VAT %"), editing ? shown.vat() : null, true),
                in.range(msg("Stok adedi", "Units in stock"), 0, Integer.MAX_VALUE, editing ? shown.stock() : null));
        in.receipt(editing ? msg("Ürün güncellendi.", "Product updated.") : msg("Ürün eklendi.", "Product added."));
    }
}
