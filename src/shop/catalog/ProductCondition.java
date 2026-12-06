package shop.catalog;

import static shop.ui.Language.msg;

/** Product conditions accepted by the inventory form and database. */
public enum ProductCondition {
    /** An unused product. */
    NEW("new"),
    /** A previously owned product. */
    SECOND_HAND("second-hand");

    /** Database representation of the condition. */
    public final String value;
    /** Associates a condition with its database value.
     * @param value stored value
     */
    ProductCondition(String value) { this.value = value; }

    /** Reads a stored condition.
     * @param value database value
     * @return matching condition
     */
    public static ProductCondition from(String value) {
        for (ProductCondition condition : values()) if (condition.value.equals(value)) return condition;
        throw new IllegalArgumentException(msg("Geçersiz ürün durumu.", "Invalid product condition."));
    }
}
