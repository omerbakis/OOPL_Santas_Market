package shop.order;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Discount policies shared by previews and coupon redemption. */
public enum CouponKind {
    /** Percentage of the tax-inclusive merchandise subtotal. */
    PERCENT {
        @Override BigDecimal reduction(BigDecimal goods, BigDecimal amount) { return goods.multiply(amount).movePointLeft(2); }
    },
    /** A fixed discount in Turkish lira. */
    FIXED {
        @Override BigDecimal reduction(BigDecimal goods, BigDecimal amount) { return amount; }
    };

    /** Calculates the discount before rounding.
     * @param goods merchandise subtotal including tax
     * @param amount stored coupon value
     * @return raw discount
     */
    abstract BigDecimal reduction(BigDecimal goods, BigDecimal amount);

    /** Applies this policy to the cart.
     * @param goods merchandise subtotal including tax
     * @param amount stored coupon value
     * @return rounded discount capped at the subtotal
     */
    public BigDecimal discount(BigDecimal goods, BigDecimal amount) {
        return reduction(goods, amount).setScale(2, RoundingMode.HALF_UP).min(goods);
    }
}
