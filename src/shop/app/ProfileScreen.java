package shop.app;

import static shop.ui.Language.msg;

import shop.account.*;
import shop.db.Database;
import java.sql.*;

/** Handles terminal input for profile operations. */
final class ProfileScreen {
    /** Prevents instantiation of this utility class. */
    private ProfileScreen() {}

    /** Prompts the signed-in user to edit their profile.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void edit(ConsoleInput in, Connection c, User user) throws SQLException {
        var current = profileValues(c, "SELECT name,surname,email FROM users WHERE user_id=?", user.id());
        System.out.println(msg("Enter mevcut değeri korur.", "Press Enter to keep a value."));
        var next = java.util.List.of(in.personalName(msg("Ad", "First name"), current.get(0)),
                in.personalName(msg("Soyad", "Last name"), current.get(1)), in.email(current.get(2)));
        if (current.equals(next)) {
            in.receipt(msg("Değişiklik yapılmadı.", "No changes made."));
            return;
        }
        Database.require(current.equals(profileValues(c, "SELECT name,surname,email FROM users WHERE user_id=? FOR UPDATE", user.id())),
                msg("Profil değişti. Tekrar inceleyin.", "The profile has changed. Review it again."));
        AccountService.updateProfile(c, user.id(), next.get(0), next.get(1), next.get(2));
        in.receipt(msg("Profil güncellendi.", "Profile updated."));
    }

    /** Handles the request to undo a profile change.
     * @param in Terminal input for the session.
     * @param c JDBC connection for the operation.
     * @param user User object for the current session.
     * @throws SQLException If the database operation fails.
     */
    static void undo(ConsoleInput in, Connection c, User user) throws SQLException {
        String sql = "SELECT u.name,u.surname,u.email,p.name,p.surname,p.email FROM users u "
                + "JOIN profile_changes p ON p.user_id=u.user_id WHERE u.user_id=?";
        var shown = profileValues(c, sql, user.id());
        System.out.println(msg("Mevcut profil: ", "Current profile: ") + String.join(" · ", shown.subList(0, 3)));
        System.out.printf(msg("Geri yüklenecek profil: %s %s · %s%n", "Profile to restore: %s %s · %s%n"), shown.get(3), shown.get(4), shown.get(5));
        if (in.confirm(msg("Önceki kişisel bilgiler geri yüklensin mi?", "Restore your previous profile details?"))) {
            Database.require(shown.equals(profileValues(c, sql + " FOR UPDATE", user.id())), msg("Profil değişti. Tekrar inceleyin.", "Your profile has changed. Review it again."));
            AccountService.undoProfileChange(c, user.id());
            in.receipt(msg("Önceki profil geri yüklendi.", "Previous profile restored."));
        }
    }

    /** Reads the current and previous values for the confirmation screen.
     * @param c connection for the operation
     * @param sql whether to lock the rows for validation
     * @param id account ID
     * @return current and previous profile values
     * @throws SQLException if the query fails
     */
    private static java.util.List<String> profileValues(Connection c, String sql, int id) throws SQLException {
        try (PreparedStatement ps = Database.prepare(c, sql, id); ResultSet rows = ps.executeQuery()) {
            Database.require(rows.next(), msg("Geri alınacak profil değişikliği yok.", "There are no profile changes to undo."));
            var values = new java.util.ArrayList<String>();
            for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) values.add(rows.getString(i));
            return values;
        }
    }
}
