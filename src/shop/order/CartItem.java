package shop.order;

import static shop.ui.Language.msg;

import java.math.*;
import shop.db.Database;

/** Snapshot of a cart line's price and stock.
 * @param productId Product ID.
 * @param sellerId Seller account ID.
 * @param name product name shown in the cart snapshot
 * @param condition New or second-hand product condition.
 * @param quantity Requested quantity.
 * @param price Net unit price.
 * @param vat VAT rate as a percentage.
 * @param stock Number of units in stock.
 * @param available Whether the product is available for sale.
 */
public record CartItem(int productId, int sellerId, String name, String condition, int quantity, BigDecimal price, BigDecimal vat, int stock, boolean available) {
    /** Validates the quantity and price of a cart line. */
    public CartItem {
        Database.require(quantity > 0 && price.signum() > 0, msg("Sepet satırı geçersiz.", "Invalid cart item."));
    }
    /** Returns the reason the cart line cannot be purchased.
     * @return an empty string if the line can be purchased, otherwise the reason it cannot
     */
    public String problem() {
        if (!available) return msg("Satın alınamıyor", "Unavailable");
        if (quantity > stock) return msg("Yetersiz stok (kalan ", "Insufficient stock (remaining: ") + stock + ")";
        return "";
    }

    /** Compares the product, quantity and pricing with the confirmed cart line.
     * @param other confirmed cart line
     * @return true if the purchase terms match
     */
    public boolean samePurchase(CartItem other) {
        return productId == other.productId && sellerId == other.sellerId && quantity == other.quantity
                && condition.equals(other.condition) && name.equals(other.name) && price.compareTo(other.price) == 0 && vat.compareTo(other.vat) == 0;
    }
    /** Multiplies the quantity by the net unit price.
     * @return the net amount for the line
     */
    public BigDecimal net() { return price.multiply(BigDecimal.valueOf(quantity)); }
    /** Rounds the line tax to the nearest hundredth of a lira.
     * @return the tax amount rounded to two decimal places
     */
    public BigDecimal tax() { return net().multiply(vat).movePointLeft(2).setScale(2, RoundingMode.HALF_UP); }
}
