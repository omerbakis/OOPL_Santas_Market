package shop.account;

import static shop.ui.Language.msg;

import java.sql.*;
import shop.db.Database;

/** Manages registration, sign-in and account roles. */
public class AccountService {
    /** Prevents instantiation of this utility class. */
    private AccountService() {}

    /** Checks profile field formats and database length limits.
     * @param name First name.
     * @param surname Last name.
     * @param email Email address.
     */
    public static void validateProfile(String name, String surname, String email) {
        Database.require(!name.isBlank() && name.length() <= 60 && !surname.isBlank() && surname.length() <= 60,
                msg("Ad ve soyad 1–60 karakter olmalı.", "First and last names must be 1–60 characters."));
        Database.require(email.length() <= 120 && email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"), msg("E-posta örneği: ad@okul.edu.tr", "Email example: name@school.edu"));
    }

    /** Creates a customer account with a unique username.
     * @param c JDBC connection for the operation.
     * @param username Username used to sign in.
     * @param password Password to verify or use for key derivation.
     * @param name First name.
     * @param surname Last name.
     * @param email Email address.
     * @throws SQLException If the database operation fails.
     */
    public static void register(Connection c, String username, String password, String name, String surname, String email) throws SQLException {
        validateProfile(name, surname, email);
        Database.require(username.matches("[\\p{L}\\p{N}_.-]{2,40}"), msg("Kullanıcı adı 2–40 harf, rakam, nokta, tire veya alt çizgi olmalı.", "Use 2–40 letters, digits, periods, hyphens or underscores for your username."));
        Database.require(!password.isBlank() && password.length() <= 128, msg("Parola 1–128 karakter olmalı.", "Passwords must be 1–128 characters."));
        Database.update(c, "INSERT INTO users(username,password_hash,name,surname,email) VALUES (?,?,?,?,?)",
                username, PasswordHasher.hash(password), name, surname, email);
    }

    /** Verifies the password and returns the user object for the account's role.
     * @param c JDBC connection for the operation.
     * @param username Username used to sign in.
     * @param password Password to verify or use for key derivation.
     * @return The authenticated user object for the account's role.
     * @throws SQLException If the database operation fails.
     */
    public static User login(Connection c, String username, String password) throws SQLException {
        try (PreparedStatement ps = Database.prepare(c, "SELECT user_id,password_hash FROM users WHERE username=?", username);
             ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next() && PasswordHasher.matches(password, rows.getString("password_hash")), msg("Kullanıcı adı veya parola hatalı.", "Incorrect username or password."));
            return load(c, rows.getInt("user_id"));
        }
    }

    /** Loads the account and constructs the user object for its current role.
     * @param c JDBC connection for the operation.
     * @param id Record ID.
     * @return the user object for the current account role
     * @throws SQLException If the database operation fails.
     */
    public static User load(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = Database.prepare(c, "SELECT role,name,surname FROM users WHERE user_id=?", id);
             ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Hesap bulunamadı.", "Account not found."));
            String fullName = rows.getString("name") + " " + rows.getString("surname");
            return switch (rows.getString("role")) {
                case "Seller" -> new Seller(id, fullName);
                case "Admin" -> new Admin(id, fullName);
                default -> new Customer(id, fullName);
            };
        }
    }

    /** Saves the previous profile before updating the account.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @param name First name.
     * @param surname Last name.
     * @param email Email address.
     * @throws SQLException If the database operation fails.
     */
    public static void updateProfile(Connection c, int userId, String name, String surname, String email) throws SQLException {
        validateProfile(name, surname, email);
        Database.require(Database.exists(c, "SELECT user_id FROM users WHERE user_id=? FOR UPDATE", userId), msg("Hesap bulunamadı.", "Account not found."));
        Database.update(c, "DELETE FROM profile_changes WHERE user_id=?", userId);
        Database.update(c, "INSERT INTO profile_changes SELECT user_id,name,surname,email FROM users WHERE user_id=?", userId);
        Database.update(c, "UPDATE users SET name=?,surname=?,email=? WHERE user_id=?", name, surname, email, userId);
    }
    /** Restores the signed-in user's previous profile once.
     * @param c JDBC connection for the operation.
     * @param userId ID of the account performing the operation.
     * @throws SQLException If the database operation fails.
     */
    public static void undoProfileChange(Connection c, int userId) throws SQLException {
        Database.require(Database.exists(c, "SELECT user_id FROM users WHERE user_id=? FOR UPDATE", userId), msg("Hesap bulunamadı.", "Account not found."));
        Database.require(Database.exists(c, "SELECT user_id FROM profile_changes WHERE user_id=?", userId), msg("Geri alınacak profil değişikliği yok.", "There are no profile changes to undo."));
        Database.update(c, "UPDATE users u JOIN profile_changes p ON p.user_id=u.user_id "
                + "SET u.name=p.name,u.surname=p.surname,u.email=p.email WHERE u.user_id=?", userId);
        Database.update(c, "DELETE FROM profile_changes WHERE user_id=?", userId);
    }
}
