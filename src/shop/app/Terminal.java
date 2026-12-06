package shop.app;

/** Displays terminal headings and plays the ASCII animations. */
public final class Terminal {
    /** Prevents instantiation of this utility class. */
    private Terminal() {}
    /** Checks whether the terminal can accept interactive input.
     * @return true for an interactive terminal
     */
    private static boolean interactive() {
        return ConsoleInput.interactive();
    }

    /** Opens a new terminal page with the supplied heading.
     * @param title page heading
     */
    static void page(String title) {
        if (interactive()) {
            if (System.getProperty("os.name").startsWith("Windows")) {
                Process clear = null;
                try {
                    // cls clears the console buffer even in classic PowerShell hosts.
                    clear = new ProcessBuilder("cmd.exe", "/d", "/c", "cls").inheritIO().start();
                    if (clear.waitFor(1, java.util.concurrent.TimeUnit.SECONDS) && clear.exitValue() == 0) {
                        if (ConsoleTable.supportsAnsi()) System.out.print("\033[3J");
                        masthead(title);
                        return;
                    }
                } catch (java.io.IOException unavailable) {
                    // Continue with the terminal fallback below.
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } finally {
                    if (clear != null && clear.isAlive()) clear.destroyForcibly();
                }
            }
            System.out.print(ConsoleTable.supportsAnsi() ? "\033[2J\033[H\033[3J" : System.lineSeparator().repeat(50));
        }
        masthead(title);
    }

    /** Waits for the user before returning from the results screen. */
    static void waitForMenu() {
        if (interactive() && System.console().readLine("%s", shop.ui.Language.msg(
                "Menüye dönmek için Enter'a basın. ", "Press Enter to return to the menu. ")) == null) {
            throw new java.util.NoSuchElementException();
        }
    }

    /** Prints the market sign and the current page title.
     * @param title localized page title
     */
    private static void masthead(String title) {
        System.out.println(ConsoleTable.ink("33;1", "  ▰ ▱ ▰ ▱ ▰") + "   " + ConsoleTable.ink("36;1", "SANTA'S MARKET"));
        System.out.println("  └─ " + title);
    }

    /** Number of text cells between the padded menu edges. */
    private static final int MENU_WIDTH = Math.max(12, Math.min(terminalColumns(), 64)) - 4;

    /** Reads the width hint exported by the shell, with a compact default.
     * @return menu width including its border
     */
    private static int terminalColumns() {
        try { return Integer.parseInt(System.getenv("COLUMNS")); }
        catch (NumberFormatException unavailable) { return 58; }
    }

    /** Opens the menu panel. */
    static void openPanel() { System.out.println("╭" + "─".repeat(MENU_WIDTH + 2) + "╮"); }

    /** Separates navigation from the main actions. */
    static void divider() { System.out.println("├" + "─".repeat(MENU_WIDTH + 2) + "┤"); }

    /** Closes the menu panel before the input prompt. */
    static void closePanel() { System.out.println("╰" + "─".repeat(MENU_WIDTH + 2) + "╯"); }

    /** Prints a wrapped row with padding outside any ANSI styling.
     * @param text visible row contents
     * @param style ANSI style or an empty string for plain text
     */
    static void panelRow(String text, String style) {
        panelRow(text, style, text.length());
    }

    /** Wraps a row and colors its prefix after measuring the plain text.
     * @param text visible row contents
     * @param style ANSI style
     * @param prefixLength length of the prefix to highlight */
    private static void panelRow(String text, String style, int prefixLength) {
        text = text.replaceAll("\\p{Cntrl}", " ");
        int start = 0;
        do {
            int count = Math.min(MENU_WIDTH, text.codePointCount(start, text.length()));
            int end = text.offsetByCodePoints(start, count);
            String part = text.substring(start, end);
            int prefix = Math.max(0, Math.min(end, prefixLength) - start);
            System.out.println("│ " + ConsoleTable.ink(style, part.substring(0, prefix)) + part.substring(prefix)
                    + " ".repeat(MENU_WIDTH - count) + " │");
            start = end;
        } while (start < text.length());
    }

    /** Prints one numbered action with a fixed-width key.
     * @param key visible selection number
     * @param label action description
     */
    static void action(int key, String label) {
        String prefix = String.format("  [%2d]", key);
        panelRow(prefix + "  " + label, "33;1", prefix.length());
    }

    /** Displays a highlighted heading.
     * @param title Terminal heading.
     */
    public static void heading(String title) {
        panelRow(title, "36;1");
    }

    /** Displays the wheel after the coupon has been committed.
     * @param reward terms of the coupon actually awarded
     */
    static void draw(shop.order.CouponService.Reward reward) {
        String percent = shop.ui.Language.msg("%10", "10%");
        String fixed = "50 TL";
        String[] slots = {percent, fixed, percent, fixed, percent, fixed};
        String winner = reward.kind() == shop.order.CouponKind.PERCENT ? percent : fixed;
        WheelAnimation.spin(slots, WheelAnimation.pickSlot(slots, winner), reward.description(), interactive());
    }

    /** Plays the shopping animation and prepares the terminal for input.
     * @param opening true for the opening animation, false for the closing animation
     */
    public static void animate(boolean opening) {
        if (!interactive()) return;
        Animasyon.init();
        try {
            if (opening) {
                Animasyon.acilis();
            } else {
                Animasyon.kapanis();
            }
        } finally {
            Animasyon.bitir();
        }
    }
}
