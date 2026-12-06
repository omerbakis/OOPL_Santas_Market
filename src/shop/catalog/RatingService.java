package shop.catalog;

import static shop.ui.Language.msg;

import java.sql.*;
import shop.db.Database;

/** Checks whether a delivered order makes the user eligible to rate the product. */
public class RatingService {
    /** Prevents instantiation of this utility class. */
    private RatingService() {}

    /** Records a user's rating for a product, replacing any previous rating.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @param productId Product ID.
     * @param score Rating from 1 to 5.
     * @throws SQLException If the database operation fails.
     */
    public static void rateProduct(Connection c, int userId, int productId, int score) throws SQLException {
        Database.require(score >= 1 && score <= 5, msg("Puan 1–5 arasında olmalı.", "Rating must be between 1 and 5."));
        boolean purchased = Database.exists(c, "SELECT o.order_id FROM orders o JOIN order_items i ON i.order_id=o.order_id "
                + "WHERE o.buyer_id=? AND i.product_id=? AND o.status='DELIVERED' LIMIT 1", userId, productId);
        Database.require(purchased, msg("Yalnız satın aldığınız ürüne puan verebilirsiniz.", "You can only rate products you have purchased."));
        Database.update(c, "INSERT INTO ratings VALUES (?,?,?) ON DUPLICATE KEY UPDATE score=?", userId, productId, score, score);
    }
}
