package shop.app;

import static shop.ui.Language.msg;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Aligns numbers to the right and text to the left in terminal tables. */
public final class ConsoleTable {
    /** Column headings in display order. */
    private final String[] headers;
    /** Table rows in insertion order. */
    private final List<Object[]> rows = new ArrayList<>();

    /** Checks whether this terminal supports ANSI escape sequences.
     * @return true when ANSI controls are supported
     */
    static boolean supportsAnsi() {
        String term = System.getenv("TERM");
        if ("dumb".equalsIgnoreCase(term)) return false;
        return !System.getProperty("os.name").startsWith("Windows") || Boolean.getBoolean("shop.wheel.ansi") || term != null
                || System.getenv("WT_SESSION") != null || System.getenv("ANSICON") != null
                || "ON".equalsIgnoreCase(System.getenv("ConEmuANSI"));
    }
    /** Colors a terminal label if the output supports ANSI.
     * @param code ANSI foreground style
     * @param text visible text
     * @return styled or plain label
     */
    static String ink(String code, String text) {
        return !code.isEmpty() && !text.isBlank() && System.getenv("NO_COLOR") == null
                && ConsoleInput.interactive() && supportsAnsi() ? "\033[" + code + "m" + text + "\033[0m" : text;
    }
    /** Index of the payment total in a receipt table. */
    private int paymentRow = -1;
    /** Creates a table with the given column headings.
     * @param headers column headings to display */
    public ConsoleTable(String... headers) {
        this.headers = headers;
    }

    /** Adds a row to the table.
     * @param cells cells in column order */
    public void add(Object... cells) {
        if (cells.length != headers.length) throw new IllegalArgumentException(msg("Tablo sütun sayısı uyuşmuyor.", "Table column count mismatch."));
        rows.add(cells);
    }

    /** Computes column widths and wraps long cells across lines. */
    public void print() {
        if (rows.isEmpty()) {
            System.out.println(msg("Kayıt yok.", "No records."));
            return;
        }
        int budget = terminalWidth();
        int[] widths = new int[headers.length];
        int[] minimum = new int[headers.length];
        for (int i = 0; i < headers.length; i++) {
            widths[i] = headers[i].length();
            minimum[i] = longestWord(headers[i]);
            for (Object[] row : rows) {
                String text = value(row[i]);
                widths[i] = Math.max(widths[i], Math.min(text.length(), Math.max(24, budget / 3)));
                minimum[i] = Math.max(minimum[i], Math.min(widths[i], longestWord(text)));
            }
        }
        int used = java.util.Arrays.stream(widths).sum() + 3 * widths.length + 1;
        while (used > budget) {
            int best = -1;
            for (int i = 0; i < widths.length; i++)
                if (widths[i] > minimum[i] && (best < 0 || widths[i] > widths[best])) best = i;
            if (best < 0) {
                printRecords(budget);
                return;
            }
            widths[best]--;
            used--;
        }
        border(widths, 1, "┌", "┬", "┐");
        printRow(headers, widths, 1, headers.length, false);
        border(widths, 1, "├", "┼", "┤");
        for (int i = 0; i < rows.size(); i++) {
            printRow(rows.get(i), widths, 1, 0, i == paymentRow);
            if (i + 1 < rows.size()) border(widths, 1, "├", "┼", "┤");
        }
        border(widths, 1, "└", "┴", "┘");
    }

    /** Measures the current interactive window again for each new table.
     * @return usable terminal width in columns, or the fallback width if detection fails
     */
    private static int terminalWidth() {
        if (ConsoleInput.interactive()) {
            boolean windows = System.getProperty("os.name").startsWith("Windows");
            Process probe = null;
            try {
                ProcessBuilder builder = windows
                        ? new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                                "[Console]::Write($Host.UI.RawUI.WindowSize.Width)")
                        : new ProcessBuilder("sh", "-c", "stty size </dev/tty");
                probe = builder.redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if (probe.waitFor(650, java.util.concurrent.TimeUnit.MILLISECONDS) && probe.exitValue() == 0) {
                    String size = new String(probe.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.US_ASCII).trim();
                    int width = Integer.parseInt(size.substring(size.lastIndexOf(' ') + 1));
                    if (width >= 12) return width;
                }
            } catch (java.io.IOException | NumberFormatException unavailable) {
                // Fall back to the launcher's width hint.
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                if (probe != null && probe.isAlive()) probe.destroyForcibly();
            }
        }
        try { return Math.max(12, Integer.parseInt(System.getenv("COLUMNS"))); }
        catch (NumberFormatException unavailable) { return 80; }
    }

    /** Measures the widest space-delimited word.
     * @param text cell or header text to measure
     * @return length of the longest word, with a minimum of one
     */
    private static int longestWord(String text) {
        int width = 1;
        for (String word : text.split(" +")) width = Math.max(width, word.length());
        return width;
    }

    /** Keeps each record together when side-by-side columns would break words.
     * @param budget maximum width of a record in terminal columns, including borders
     */
    private void printRecords(int budget) {
        int label = 1;
        for (String header : headers) label = Math.max(label, header.length());
        label = Math.min(label, (budget - 7) / 2);
        int[] widths = {label, budget - 7 - label};
        border(widths, 1, "┌", "┬", "┐");
        for (int n = 0; n < rows.size(); n++) {
            if (n > 0) border(widths, 1, "├", "┼", "┤");
            for (int i = 0; i < headers.length; i++)
                printRow(new Object[]{headers[i], rows.get(n)[i]}, widths, 1, 1, n == paymentRow);
        }
        border(widths, 1, "└", "┴", "┘");
    }

    /** Draws a horizontal rule with column intersections.
     * @param widths content width of each column, excluding padding
     * @param padding number of spaces reserved on each side of a cell
     * @param left glyph at the left edge
     * @param middle glyph at each internal column boundary
     * @param right glyph at the right edge
     */
    private static void border(int[] widths, int padding, String left, String middle, String right) {
        var rule = new java.util.StringJoiner(middle, left, right);
        for (int width : widths) rule.add("─".repeat(width + 2 * padding));
        System.out.println(rule);
    }

    /** Builds the itemized monetary summary used in checkout and order history.
     * @param net merchandise before tax
     * @param tax total VAT
     * @param discount coupon deduction
     * @param shipping shipping charge
     * @param total amount payable
     * @return localized receipt table
     */
    public static ConsoleTable totals(java.math.BigDecimal net, java.math.BigDecimal tax,
            java.math.BigDecimal discount, java.math.BigDecimal shipping, java.math.BigDecimal total) {
        var table = new ConsoleTable(msg("Sipariş özeti", "Order summary"), msg("Tutar (TL)", "Amount (TL)"));
        table.add(msg("Ürünler (net)", "Items (net)"), net);
        table.add(msg("KDV", "VAT"), tax);
        table.add(msg("Kupon indirimi", "Coupon discount"), discount.negate());
        table.add(msg("Kargo", "Shipping"), shipping);
        table.paymentRow = table.rows.size();
        table.add(msg("Genel toplam", "Total"), total);
        return table;
    }

    /** Formats a value for display.
     * @param cell value to display
     * @return cell text formatted for a single line
     */
    private static String value(Object cell) {
        return Objects.toString(cell, "—").replaceAll("\\p{Cntrl}", " ");
    }

    /** Prints the physical lines of a table row.
     * @param headerCells number of leading header cells
     * @param payment whether this is the payment total
     * @param row cells
     * @param padding spaces beside each cell
     * @param widths column widths
     */
    private static void printRow(Object[] row, int[] widths, int padding, int headerCells, boolean payment) {
        List<List<String>> cells = new ArrayList<>();
        int height = 1;
        for (int i = 0; i < row.length; i++) {
            var lines = new ArrayList<String>();
            String text = value(row[i]);
            while (text.length() > widths[i]) {
                int end = text.lastIndexOf(' ', widths[i]);
                if (end <= 0) end = widths[i];
                lines.add(text.substring(0, end));
                text = text.substring(end).stripLeading();
            }
            lines.add(text);
            cells.add(lines);
            height = Math.max(height, lines.size());
        }
        String margin = " ".repeat(padding);
        for (int line = 0; line < height; line++) {
            StringBuilder output = new StringBuilder("│");
            for (int i = 0; i < row.length; i++) {
                var lines = cells.get(i);
                String part = line < lines.size() ? lines.get(line) : "";
                String pad = " ".repeat(widths[i] - part.length());
                part = ink(i < headerCells ? "36;1" : payment ? "32;1" : "", part);
                output.append(margin).append(row[i] instanceof Number ? pad + part : part + pad).append(margin).append("│");
            }
            System.out.println(output);
        }
    }
}
