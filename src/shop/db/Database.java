package shop.db;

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
}
