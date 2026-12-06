package shop.app;

import static shop.ui.Language.msg;

import java.util.NoSuchElementException;
import java.util.Scanner;

/** Reads lines from the terminal or redirected input. The back command cancels the current operation. */
public class ConsoleInput {
    /** Detects interactive input on Java 17 and on newer console providers.
     * @return true when input can be read from the terminal
     */
    static boolean interactive() {
        var console = System.console();
        if (console == null) return false;
        try {
            return (boolean) java.io.Console.class.getMethod("isTerminal").invoke(console);
        } catch (NoSuchMethodException olderJava) {
            return true;
        } catch (ReflectiveOperationException unavailable) {
            return false;
        }
    }
    /** Initializes the terminal input reader. */
    public ConsoleInput() {}
    /** Line reader for the terminal input stream. */
    private final Scanner scanner = new Scanner(System.in, java.nio.charset.StandardCharsets.UTF_8);
    /** Displays the prompt and reads a line. End of input signals the end of the session.
     * @param prompt Input prompt.
     * @return The line entered by the user.
     */
    public String text(String prompt) {
        return checked(readLine(prompt));
    }

    /** Prompts for the application language. Pressing Enter selects Turkish. */
    public void chooseLanguage() {
        while (true) {
            String choice = readLine("1 Türkçe [Enter]   2 English").strip();
            if (choice.isEmpty() || choice.equals("1") || choice.equals("2")) {
                shop.ui.Language.selectEnglish(choice.equals("2"));
                return;
            }
            System.out.println("1 veya 2 seçin / Choose 1 or 2.");
        }
    }

    /** Reads a line from the active input source.
     * @param prompt input prompt
     * @return raw input line
     */
    private String readLine(String prompt) {
        if (interactive()) {
            String value = System.console().readLine("%s > ", prompt);
            if (value == null) throw new NoSuchElementException();
            return value;
        }
        System.out.print(prompt + " > ");
        if (!scanner.hasNextLine()) throw new NoSuchElementException();
        return scanner.nextLine();
    }

    /** Reads a password with star masking in an interactive terminal.
     * @return password entered by the user
     */
    public String password() {
        return password(msg("Parola", "Password"));
    }

    /** Prompts for a password and masks typed characters.
     * @param label prompt text
     * @return entered password
     */
    private String password(String label) {
        if (!interactive()) return text(label);
        System.out.print(label + " > ");
        System.out.flush();
        Process reader;
        try {
            reader = maskedReader().redirectInput(ProcessBuilder.Redirect.INHERIT)
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        } catch (java.io.IOException unavailable) {
            return consolePassword();
        }
        try (var result = reader.getInputStream()) {
            byte[] bytes = result.readAllBytes();
            try {
                int status = reader.waitFor();
                if (status == 42) throw new NoSuchElementException();
                if (status == 0) return checked(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
            } finally {
                java.util.Arrays.fill(bytes, (byte) 0);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new NoSuchElementException();
        } catch (java.io.IOException unavailable) {
            // Retry through the console after releasing the helper.
        } finally {
            if (reader.isAlive()) {
                reader.destroyForcibly();
                try { reader.waitFor(); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new NoSuchElementException();
                }
            }
        }
        System.out.println();
        System.out.print(label + " > ");
        System.out.flush();
        return consolePassword();
    }

    /** Reads a password directly from the console when the masking helper fails.
     * @return validated password input
     */
    private static String consolePassword() {
        char[] chars = System.console().readPassword();
        if (chars == null) throw new NoSuchElementException();
        try { return checked(new String(chars)); }
        finally { java.util.Arrays.fill(chars, (char) 0); }
    }

    /** Creates a reader that writes masks to the terminal and returns the value through a pipe.
     * @return reader process configured for the current platform
     */
    private static ProcessBuilder maskedReader() {
        if (System.getProperty("os.name").startsWith("Windows")) {
            String shell = java.nio.file.Path.of(System.getenv("SystemRoot"), "System32",
                    "WindowsPowerShell", "v1.0", "powershell.exe").toString();
            String script = """
                    $ErrorActionPreference = 'Stop'
                    [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
                    $value = [Text.StringBuilder]::new()
                    while ($true) {
                        $key = [Console]::ReadKey($true)
                        if ($key.Key -eq 'Enter') { break }
                        if ($key.Key -eq 'Backspace') {
                            if ($value.Length -gt 0) {
                                $value.Length -= 1
                                if ($value.Length -gt 0 -and [char]::IsHighSurrogate($value[$value.Length-1])) { $value.Length -= 1 }
                                [Console]::Error.Write([string][char]8 + ' ' + [char]8)
                            }
                        } elseif ([int]$key.KeyChar -in 4,26) {
                            exit 42
                        } elseif (![char]::IsControl($key.KeyChar)) {
                            [void]$value.Append($key.KeyChar)
                            if (![char]::IsLowSurrogate($key.KeyChar)) { [Console]::Error.Write('*') }
                        }
                    }
                    [Console]::Error.WriteLine()
                    [Console]::Write($value.ToString())
                    """;
            return new ProcessBuilder(shell, "-NoLogo", "-NoProfile", "-Command", script);
        }
        String script = """
                value=''
                while IFS= read -rsn1 key; do
                    case "$key" in
                        '') printf '\\n' >&2; printf '%s' "$value"; exit 0 ;;
                        $'\\x7f'|$'\\b') if [[ -n $value ]]; then value=${value%?}; printf '\\b \\b' >&2; fi ;;
                        $'\\x04') exit 42 ;;
                        $'\\e') if IFS= read -rsn1 -t 0.1 next && [[ $next == '[' || $next == 'O' ]]; then
                                    while IFS= read -rsn1 -t 0.1 next && [[ $next != [@-~] ]]; do :; done
                                fi ;;
                        [[:cntrl:]]) ;;
                        *) value+="$key"; printf '*' >&2 ;;
                    esac
                done
                exit 1
                """;
        return new ProcessBuilder("/bin/bash", "-c", script);
    }

    /** Validates the input and handles the command to return to the previous menu.
     * @param raw input line
     * @return trimmed input
     */
    private static String checked(String raw) {
        String value = raw.strip();
        if (value.equals(msg("/geri", "/back"))) throw new IllegalArgumentException(msg("Önceki menüye dönüldü.", "Returned to the previous menu."));
        return value;
    }
    /** Repeats the prompt until the user enters an integer or cancels.
     * @param prompt Input prompt.
     * @return the integer entered by the user
     */
    public int number(String prompt) {
        return number(prompt, null);
    }

    /** Reads an integer with an optional default.
     * @param current value retained when the user presses Enter
     * @param prompt input prompt
     * @return entered integer or the default
     */
    int number(String prompt, Integer current) {
        while (true) {
            try { return Integer.parseInt(field(prompt, current == null ? null : current.toString())); }
            catch (NumberFormatException error) { System.out.println("  ! " + msg("Tam sayı girin veya /geri yazın.", "Enter a whole number or type /back.")); }
        }
    }
    /** Reads a field until validation succeeds.
     * @param prompt field label
     * @param current default value
     * @param valid validation rule
     * @param explanation message for invalid input
     * @return validated value
     */
    String validated(String prompt, String current, java.util.function.Predicate<String> valid, String explanation) {
        while (true) {
            String value = field(prompt, current);
            if (valid.test(value)) return value;
            System.out.println("  ! " + explanation);
        }
    }

    /** Reads a first or last name.
     * @param prompt field label
     * @param current default value
     * @return validated name
     */
    String personalName(String prompt, String current) {
        return validated(prompt, current, value -> !value.isBlank() && value.length() <= 60,
                msg("1–60 karakter girin.", "Enter 1–60 characters."));
    }

    /** Reads an email address.
     * @param current default address
     * @return validated address
     */
    String email(String current) {
        return validated(msg("E-posta", "Email"), current,
                value -> value.length() <= 120 && value.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"),
                msg("E-posta örneği: ad@okul.edu.tr", "Email example: name@school.edu"));
    }

    /** Reads a new account name.
     * @return validated username
     */
    String username() {
        return validated(msg("Kullanıcı adı", "Username"), null, value -> value.matches("[\\p{L}\\p{N}_.-]{2,40}"),
                msg("2–40 harf, rakam, nokta, tire veya alt çizgi girin.", "Use 2–40 letters, digits, periods, hyphens or underscores."));
    }

    /** Reads a printable store name.
     * @param prompt field label
     * @return validated store name
     */
    String storeName(String prompt) {
        return validated(prompt, null, value -> !value.isEmpty() && value.codePointCount(0, value.length()) <= 60
                && value.codePoints().noneMatch(Character::isISOControl),
                msg("1–60 yazdırılabilir karakter girin.", "Enter 1–60 printable characters."));
    }

    /** Reads a product price or tax rate.
     * @param prompt field label
     * @param current default value
     * @param tax whether the value is a VAT percentage
     * @return validated decimal
     */
    java.math.BigDecimal productAmount(String prompt, java.math.BigDecimal current, boolean tax) {
        while (true) {
            var value = decimal(prompt, current);
            if (tax ? value.compareTo(java.math.BigDecimal.valueOf(100)) <= 0 : value.signum() > 0) return value;
            System.out.println(tax ? msg("KDV 0–100 arasında olmalı.", "VAT must be between 0 and 100.")
                    : msg("Fiyat sıfırdan büyük olmalı.", "Price must be positive."));
        }
    }

    /** Reads an integer within inclusive bounds.
     * @param prompt field label
     * @param min inclusive lower bound
     * @param max inclusive upper bound
     * @param current default value
     * @return selected number
     */
    int range(String prompt, int min, int max, Integer current) {
        while (true) {
            int value = number(prompt, current);
            if (value >= min && value <= max) return value;
            System.out.println("  ! " + msg("Geçerli aralık: ", "Valid range: ") + min + "–" + max);
        }
    }

    /** Reads an identifier from the displayed choices.
     * @param prompt field label
     * @param ids selectable IDs
     * @param empty result for empty input, or null
     * @param allowZero whether zero finishes selection
     * @return selected identifier or navigation value
     */
    int listed(String prompt, java.util.Collection<Integer> ids, Integer empty, boolean allowZero) {
        while (true) {
            String raw = text(prompt);
            if (raw.isEmpty() && empty != null) return empty;
            try {
                int value = Integer.parseInt(raw);
                if (ids.contains(value) || (allowZero && value == 0)) return value;
            } catch (NumberFormatException ignored) {
                // Both invalid numbers and unknown identifiers repeat this prompt.
            }
            System.out.println("  ! " + msg("Listeden geçerli bir numara seçin.", "Choose a valid number from the list."));
        }
    }

    /** Repeats the prompt until the user confirms or declines.
     * @param prompt Input prompt.
     * @return true if the user confirms
     */
    public boolean confirm(String prompt) {
        while (true) {
            String value = text(prompt + msg(" [e/h]", " [y/n]"));
            if (value.equalsIgnoreCase(msg("e", "y"))) return true;
            if (value.equalsIgnoreCase(msg("h", "n"))) return false;
            System.out.println(msg("e veya h girin.", "Enter y or n."));
        }
    }

    /** Reads and confirms a new password.
     * @return confirmed password
     */
    String registeredPassword() {
        while (true) {
            String first = password();
            if (first.isBlank() || first.length() > 128) {
                System.out.println(msg("Parola 1–128 karakter olmalı.", "Enter a password of 1–128 characters."));
                continue;
            }
            if (first.equals(password(msg("Parolayı doğrula", "Confirm password")))) return first;
            System.out.println(msg("Parolalar eşleşmedi. Tekrar girin.", "Passwords do not match. Try again."));
        }
    }

    /** Reads a field and uses the displayed default on empty input.
     * @param current value retained when the user presses Enter
     * @param prompt input prompt
     * @return entered text or the default
     */
    String field(String prompt, String current) {
        if (current == null) return text(prompt);
        String value = text(prompt + " [" + current + "]");
        return value.isEmpty() ? current : value;
    }

    /** Reads a monetary amount using either a comma or a period as the decimal separator.
     * @param prompt Input prompt.
     * @return the amount entered by the user
     */
    public java.math.BigDecimal decimal(String prompt) {
        return decimal(prompt, null);
    }

    /** Reads a monetary value with an optional default.
     * @param current value retained when the user presses Enter
     * @param prompt input prompt
     * @return entered amount or the default
     */
    java.math.BigDecimal decimal(String prompt, java.math.BigDecimal current) {
        while (true) {
            String value = field(prompt + msg(" (ör. 125,50)", " (e.g. 125.50)"), current == null ? null : current.toPlainString());
            if (value.matches("\\d{1,10}([.,]\\d{1,2})?")) return new java.math.BigDecimal(value.replace(',', '.'));
            System.out.println(msg("Negatif olmayan, en fazla iki ondalıklı bir tutar girin.", "Enter a nonnegative amount with up to two decimal places."));
        }
    }

    /** Receipt to display after the transaction commits. */
    private String receipt;
    /** Queues a receipt to display after the transaction commits.
     * @param message Message to display to the user.
     */
    public void receipt(String message) { receipt = message; }
    /** Displays the receipt after commit and clears the pending message. */
    public void showReceipt() {
        if (receipt != null) System.out.println(System.lineSeparator() + "  ✓ " + receipt);
        receipt = null;
    }
}
