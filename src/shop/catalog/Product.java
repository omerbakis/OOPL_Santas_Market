package shop.catalog;

import static shop.ui.Language.msg;
import static shop.ui.Language.term;

import java.math.BigDecimal;
import shop.db.Database;

/** Immutable catalog entry. */
public final class Product {
    /** Record ID. */
    private final int id;
    /** Store name displayed in the catalog. */
    private final String storeName;
    /** Number of units in stock. */
    private final int stock;
    /** Product name. */
    private final String name;
    /** Product category. */
    private final String category;
    /** Whether the product is new or second-hand. */
    private final String condition;
    /** Net unit price. */
    private final BigDecimal price;
    /** VAT rate as a percentage. */
    private final BigDecimal vat;
    /** Average product rating. */
    private final BigDecimal rating;
    /** Validates the catalog fields and constructs the product.
     * @param id Record ID.
     * @param storeName Store name displayed in the catalog.
     * @param name Product name.
     * @param category Product category.
     * @param condition Whether the product is new or second-hand.
     * @param price Net unit price.
     * @param vat VAT rate as a percentage.
     * @param stock Number of units in stock.
     * @param rating Average product rating.
     */
    public Product(int id, String storeName, String name, String category, String condition, BigDecimal price, BigDecimal vat, int stock, BigDecimal rating) {
        Database.require(price.signum() > 0 && stock >= 0, msg("Ürün fiyatı pozitif, stok sıfır veya üzeri olmalı.", "Price must be positive and stock cannot be negative."));
        this.id = id;
        this.storeName = storeName;
        this.name = name;
        this.category = category;
        this.condition = condition;
        this.price = price;
        this.vat = vat;
        this.stock = stock;
        this.rating = rating;
    }
    /** Returns the catalog row in display order.
     * @return product values in catalog column order */
    public Object[] catalogCells() {
        return new Object[]{id, name, term(category), term(condition), price, vat, price.add(price.multiply(vat).movePointLeft(2)).setScale(2, java.math.RoundingMode.HALF_UP), stock, storeName, rating};
    }

    /** Formats the catalog entry as a single line of text.
     * @return the formatted catalog entry
     */
    @Override
    public String toString() {
        return String.format(msg("#%d  %s | %s | %s | %s TL + %%%s VAT | stok %d | mağaza %s | puan %s", "#%d  %s | %s | %s | %s TL + %%%s VAT | stock %d | store %s | rating %s"),
                id, name, term(category), term(condition), price, vat, stock, storeName, rating == null ? msg("Henüz puan yok", "Not rated") : rating);
    }
}
