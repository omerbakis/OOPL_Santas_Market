package shop.app;

import static shop.ui.Language.msg;

import java.sql.*;
import java.util.NoSuchElementException;
import shop.account.*;
import shop.db.Database;

/** Application entry point and sign-in loop. */
public class Main {
    /** Prevents instantiation of this utility class. */
    private Main() {}

    /** Runs the terminal until the user exits or the input stream closes.
     * @param args Command-line arguments.
     */
    public static void main(String[] args) {
        if (!ConsoleInput.interactive()) {
            System.setOut(new java.io.PrintStream(System.out, true, java.nio.charset.StandardCharsets.UTF_8));
        }
        ConsoleInput in = new ConsoleInput();
        try {
            Terminal.page("Dil / Language");
            in.chooseLanguage();
            if (ConsoleInput.interactive()) {
                Animasyon.init();
                try { Animasyon.acilis(); } finally { Animasyon.bitir(); }
            }
            String notice = null;
            while (true) {
                Terminal.page(msg("Hoş geldiniz", "Welcome"));
                if (notice != null) { System.out.println(notice); notice = null; }
                Terminal.openPanel();
                Terminal.action(1, msg("Giriş yap", "Log in"));
                Terminal.action(2, msg("Hesap oluştur", "Register"));
                Terminal.divider();
                Terminal.action(0, msg("Çıkış", "Exit"));
                Terminal.closePanel();
                try {
                    int choice = in.number(msg("Seçim", "Choice"));
                    if (choice == 0) break;
                    if (choice != 1 && choice != 2) { notice = msg("0, 1 veya 2 seçin.", "Choose 0, 1 or 2."); continue; }
                    Terminal.page(choice == 1 ? msg("Giriş yap", "Log in") : msg("Hesap oluştur", "Register"));
                    System.out.println(msg("Herhangi bir alanda /geri yazıp Enter ile ana menüye dönebilirsiniz.",
                            "Type /back and press Enter at any prompt to return to the main menu."));
                    if (choice == 2) System.out.println(msg(
                            "Kullanıcı adı: 2–40 harf, rakam, nokta, tire veya alt çizgi. Parola: 1–128 karakter. E-posta: ad@okul.edu.tr",
                            "Username: 2–40 letters, digits, periods, hyphens or underscores. Password: 1–128 characters. Email: name@school.edu"));
                    String username = choice == 2 ? availableUsername(in) : in.text(msg("Kullanıcı adı", "Username"));
                    String password = choice == 2 ? in.registeredPassword() : in.password();
                    if (choice == 2) {
                        String name = in.personalName(msg("Ad", "First name"), null);
                        String surname = in.personalName(msg("Soyad", "Last name"), null);
                        String email = in.email(null);
                        while (true) {
                            try (Connection c = Database.open()) {
                                AccountService.register(c, username, password, name, surname, email);
                                break;
                            } catch (SQLException duplicate) {
                                if (duplicate.getErrorCode() != 1062) throw duplicate;
                            }
                            System.out.println(msg("Bu kullanıcı adı alınmış.", "This username is taken."));
                            username = availableUsername(in);
                        }
                        notice = msg("Müşteri hesabı açıldı. Giriş yapabilirsiniz.", "Customer account created. You can now log in.");
                        continue;
                    }
                    User user;
                    while (true) {
                        try (Connection c = Database.open()) {
                            user = AccountService.login(c, username, password);
                            break;
                        } catch (IllegalArgumentException invalid) {
                            System.out.println(invalid.getMessage());
                        }
                        username = in.text(msg("Kullanıcı adı", "Username"));
                        password = in.password();
                    }
                    ShopMenu.session(in, user);
                } catch (IllegalArgumentException error) {
                    notice = error.getMessage();
                } catch (SQLException error) {
                    notice = ShopMenu.databaseMessage(error);
                } catch (NoSuchElementException end) {
                    throw end;
                } catch (RuntimeException unexpected) {
                    notice = msg("İşlem tamamlanamadı. Yeniden giriş yapabilirsiniz.", "Could not complete the operation. You can log in again.");
                }
            }
        } catch (NoSuchElementException end) {
            System.out.println(msg("Giriş akışı kapandı.", "Input closed."));

        }
    }
    /** Reads registration names until one is available.
     * @param in terminal input
     * @return an available username
     * @throws SQLException if the availability check fails
     */
    private static String availableUsername(ConsoleInput in) throws SQLException {
        while (true) {
            String username = in.username();
            try (Connection c = Database.open()) {
                if (!Database.exists(c, "SELECT 1 FROM users WHERE username=?", username)) return username;
            }
            System.out.println(msg("Bu kullanıcı adı kullanılıyor. Başka bir kullanıcı adı girin.",
                    "This username is taken. Enter a different username."));
        }
    }
}
