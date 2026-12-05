package shop.app;

import static shop.ui.Language.msg;

import shop.account.*;
import shop.db.Database;
import java.sql.*;
import shop.catalog.*;

/** Handles terminal input for catalog and inventory operations. */
final class CatalogScreen {
    /** Prevents instantiation of this utility class. */
    private CatalogScreen() {}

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
            int field = in.range(msg("Sırala: 1 Ad  2 KDV dahil fiyat", "Sort by: 1 Name  2 Price incl. VAT"), 1, 2, null);
            int direction = in.range(msg("1 Artan  2 Azalan", "1 Ascending  2 Descending"), 1, 2, null);
            var products = CatalogService.search(c, query, field, direction == 2, store, category);
            if (products.isEmpty()) {
                System.out.println(msg("Eşleşen ürün yok.", "No matching products."));
                if (query.isEmpty() && store == null && category == null) return;
                continue;
            }
            ConsoleTable table = new ConsoleTable("ID", msg("Ürün", "Product"), msg("Kategori", "Category"), msg("Durum", "Condition"), "Net TL", msg("KDV %", "VAT %"), msg("KDV dahil TL","Incl. VAT TL"), msg("Stok", "Stock"), msg("Mağaza", "Store"));
            for (Product product : products) table.add(product.catalogCells());
            table.print();
            return;
        }
    }
}
