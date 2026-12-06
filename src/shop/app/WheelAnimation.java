package shop.app;

import static shop.ui.Language.msg;

import java.io.PrintStream;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * ASCII "wheel of fortune" shown when a customer draws a coupon.
 *
 * <p>On terminals that understand ANSI escape codes (Windows Terminal, VS Code, Linux and macOS
 * terminals) the wheel is a colored circle that spins under a fixed pointer and slowly comes to a
 * stop on the winning slice. On other consoles (for example classic Windows cmd) it falls back to
 * the plain one-line strip that needs no escape codes. The outcome is decided before the
 * animation starts; the animation is purely visual.
 *
 * <p>Set the system property {@code shop.wheel.classic=true} or the environment variable
 * {@code NO_COLOR} to force the plain strip.
 */
public final class WheelAnimation {
    /** Number of slots visible at once in the plain strip. The middle one sits under the pointer. */
    private static final int VISIBLE = 5;
    /** Inner width of one slot in the plain strip, in characters. */
    private static final int SLOT_WIDTH = 9;
    /** Number of full laps before the wheel starts to stop. */
    private static final int LAPS = 3;
    /** Radius of the round wheel in text rows. A column is about half as wide as a row is tall. */
    private static final int RADIUS = 8;
    /** Number of frames of the round animation. */
    private static final int FRAMES = 110;
    /** Pause between two frames of the round animation in milliseconds. */
    private static final long FRAME_MILLIS = 40;
    /** Longest label that is drawn inside a slice. */
    private static final int LABEL_MAX = 7;
    /** How far from the center the labels are drawn, as a fraction of the radius. */
    private static final double LABEL_RADIUS = 0.55;
    /** ANSI control sequence introducer. */
    private static final String ESC = "\u001b[";
    /** ANSI reset sequence. */
    private static final String RESET = ESC + "0m";
    /** Background color codes of the slices. */
    private static final int[] BACKGROUND = {41, 43, 42, 46, 44, 45};
    /** Text color codes that read well on the matching background. */
    private static final int[] FOREGROUND = {97, 30, 30, 30, 97, 97};
    /** Full circle in radians. */
    private static final double TAU = 2 * Math.PI;

    /** Prevents instantiation of this utility class. */
    private WheelAnimation() {}

    /**
     * Picks a random slot whose label matches the reward, so repeated wins do not always land on
     * the same slot.
     *
     * @param labels slot labels around the wheel
     * @param label the label of the reward that was actually won
     * @return the index of a slot with that label, or 0 if none matches
     */
    public static int pickSlot(String[] labels, String label) {
        int[] matches = new int[labels.length];
        int count = 0;
        for (int i = 0; i < labels.length; i++) {
            if (labels[i].equals(label)) matches[count++] = i;
        }
        return count == 0 ? 0 : matches[ThreadLocalRandom.current().nextInt(count)];
    }

    /**
     * Spins the wheel and stops on the winning slot.
     *
     * @param labels slot labels around the wheel (at least two)
     * @param winner index of the slot the wheel must stop on
     * @param result text shown in the result box, for example "10% coupon"
     * @param animate false prints only the result, for redirected input or output
     */
    public static void spin(String[] labels, int winner, String result, boolean animate) {
        spin(labels, winner, result, animate, System.out);
    }

    /**
     * Same as {@link #spin(String[], int, String, boolean)} but writes to the given stream.
     *
     * @param labels slot labels around the wheel (at least two)
     * @param winner index of the slot the wheel must stop on
     * @param result text shown in the result box
     * @param animate false prints only the result
     * @param out destination stream
     */
    static void spin(String[] labels, int winner, String result, boolean animate, PrintStream out) {
        if (labels.length < 2 || winner < 0 || winner >= labels.length) {
            throw new IllegalArgumentException("Wheel needs at least two slots and a valid winner.");
        }
        String text = msg("KAZANDINIZ: ", "YOU WON: ") + result;
        if (!animate) {
            printResult(out, text, false);
        } else if (colorSupported()) {
            spinRound(labels, winner, out);
            printResult(out, text, true);
        } else {
            spinStrip(labels, winner, out);
            printResult(out, text, false);
        }
    }

    /**
     * Checks whether the terminal can show colors and move the cursor.
     *
     * @return true if the round colored wheel can be drawn
     */
    private static boolean colorSupported() {
        if (System.getenv("NO_COLOR") != null || Boolean.getBoolean("shop.wheel.classic")) {
            return false;
        }
        if ("dumb".equalsIgnoreCase(System.getenv("TERM"))) return false;
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            return Boolean.getBoolean("shop.wheel.ansi")
                    || System.getenv("WT_SESSION") != null
                    || System.getenv("TERM_PROGRAM") != null
                    || System.getenv("ANSICON") != null
                    || "ON".equals(System.getenv("ConEmuANSI"));
        }
        String term = System.getenv("TERM");
        return term != null && !term.isBlank();
    }

    /**
     * Spins the round colored wheel. The wheel turns clockwise and the pointer is at the top.
     *
     * @param labels slot labels around the wheel
     * @param winner index of the slice that must end up under the pointer
     * @param out destination stream
     */
    private static void spinRound(String[] labels, int winner, PrintStream out) {
        double sector = TAU / labels.length;
        // Stop somewhere inside the winning slice, not always exactly in its middle.
        double jitter = (ThreadLocalRandom.current().nextDouble() - 0.5) * 0.5;
        double target = -(winner + 0.5 + jitter) * sector;
        double begin = ThreadLocalRandom.current().nextDouble() * TAU;
        double travel = LAPS * TAU + mod(target - begin, TAU);
        int width = 4 * RADIUS + 1;

        out.println();
        out.println(center(msg("ŞANS ÇARKI", "WHEEL OF FORTUNE"), width));
        out.println(" ".repeat(width / 2) + ESC + "1;91mV" + RESET);
        out.print(ESC + "?25l");
        try {
            for (int i = 0; i <= FRAMES; i++) {
                double progress = (double) i / FRAMES;
                double eased = 1 - Math.pow(1 - progress, 3);
                out.print(round(labels, begin + travel * eased));
                if (i < FRAMES) out.print(ESC + (2 * RADIUS + 1) + "A");
                out.flush();
                Thread.sleep(FRAME_MILLIS);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            out.print(round(labels, begin + travel));
        } finally {
            out.print(ESC + "?25h");
            out.flush();
        }
    }

    /**
     * Draws the round wheel once.
     *
     * @param labels slot labels around the wheel
     * @param rot clockwise rotation of the wheel in radians
     * @return the frame as text, one line per row, ready to print
     */
    private static String round(String[] labels, double rot) {
        int slots = labels.length;
        double sector = TAU / slots;
        int size = 2 * RADIUS + 1;
        int width = 4 * RADIUS + 1;

        char[][] text = new char[size][width];
        for (int i = 0; i < slots; i++) {
            String label = labels[i].length() > LABEL_MAX ? labels[i].substring(0, LABEL_MAX) : labels[i];
            double angle = (i + 0.5) * sector + rot;
            double r = RADIUS * LABEL_RADIUS;
            int row = (int) Math.round(RADIUS - r * Math.cos(angle));
            int col = (int) Math.round(2 * RADIUS + 2 * r * Math.sin(angle) - label.length() / 2.0);
            for (int k = 0; k < label.length(); k++) {
                int c = col + k;
                if (row >= 0 && row < size && c >= 0 && c < width) text[row][c] = label.charAt(k);
            }
        }

        StringBuilder frame = new StringBuilder();
        for (int y = 0; y < size; y++) {
            String previous = "";
            for (int x = 0; x < width; x++) {
                double dx = (x - 2 * RADIUS) / 2.0;
                double dy = y - RADIUS;
                double dist = Math.hypot(dx, dy);
                String style;
                char ch = ' ';
                if (dist > RADIUS) {
                    style = RESET;
                } else if (dist > RADIUS - 1.4 || dist < 1.0) {
                    style = ESC + "30;47m";
                } else {
                    double local = mod(Math.atan2(dx, -dy) - rot, TAU);
                    int idx = Math.min((int) (local / sector), slots - 1);
                    double into = local - idx * sector;
                    double edge = Math.min(into, sector - into) * dist;
                    if (text[y][x] != 0) ch = text[y][x];
                    if (edge < 0.4) {
                        style = ESC + "97;40m";
                    } else {
                        int c = colorIndex(idx, slots);
                        style = ESC + "1;" + FOREGROUND[c] + ";" + BACKGROUND[c] + "m";
                    }
                }
                if (!style.equals(previous)) {
                    frame.append(style);
                    previous = style;
                }
                frame.append(ch);
            }
            frame.append(RESET).append('\n');
        }
        return frame.toString();
    }

    /**
     * Chooses the color of a slice so that neighbours never look the same.
     *
     * @param index slice number
     * @param slots total number of slices
     * @return index into the color tables
     */
    private static int colorIndex(int index, int slots) {
        int c = index % BACKGROUND.length;
        if (index == slots - 1 && c == 0) c = 3;
        return c;
    }

    /**
     * Positive modulo for angles.
     *
     * @param value the angle
     * @param modulus the period
     * @return value wrapped into the range from 0 up to modulus
     */
    private static double mod(double value, double modulus) {
        double r = value % modulus;
        return r < 0 ? r + modulus : r;
    }

    /**
     * Plain one-line strip used when the terminal cannot show colors.
     *
     * @param labels slot labels around the wheel
     * @param winner index of the slot the strip must stop on
     * @param out destination stream
     */
    private static void spinStrip(String[] labels, int winner, PrintStream out) {
        int slots = labels.length;
        int start = ThreadLocalRandom.current().nextInt(slots);
        int steps = LAPS * slots + Math.floorMod(winner - start, slots);
        out.println();
        out.println(center(msg("ŞANS ÇARKI", "WHEEL OF FORTUNE"), frameWidth()));
        out.println(" ".repeat(pointerColumn()) + "v");
        try {
            for (int i = 0; i <= steps; i++) {
                out.print("\r" + frame(labels, (start + i) % slots));
                out.flush();
                double progress = (double) i / steps;
                Thread.sleep(35 + (long) (230 * progress * progress * progress));
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            out.print("\r" + frame(labels, winner));
        }
        out.println();
        out.println(" ".repeat(pointerColumn()) + "^");
    }

    /**
     * Builds one frame of the plain strip with the given slot under the pointer.
     *
     * @param labels slot labels around the wheel
     * @param centerIndex index of the slot under the pointer
     * @return the frame text; every frame has the same width
     */
    private static String frame(String[] labels, int centerIndex) {
        StringBuilder line = new StringBuilder();
        for (int offset = -(VISIBLE / 2); offset <= VISIBLE / 2; offset++) {
            String cell = center(labels[Math.floorMod(centerIndex + offset, labels.length)], SLOT_WIDTH);
            line.append(offset == 0 ? ">[" + cell + "]<" : " " + cell + " ");
        }
        return line.toString();
    }

    /**
     * Computes the width of one full strip frame.
     *
     * @return the width of one full frame in characters
     */
    private static int frameWidth() {
        return (VISIBLE - 1) * (SLOT_WIDTH + 2) + SLOT_WIDTH + 4;
    }

    /**
     * Computes where the pointer of the plain strip is drawn.
     *
     * @return the zero-based column of the pointer, above the middle slot
     */
    private static int pointerColumn() {
        return (VISIBLE / 2) * (SLOT_WIDTH + 2) + (SLOT_WIDTH + 4) / 2;
    }

    /**
     * Prints the result in a box.
     *
     * @param out destination stream
     * @param text the text inside the box
     * @param color true to print the box in bold green
     */
    private static void printResult(PrintStream out, String text, boolean color) {
        String bar = "+" + "-".repeat(text.length() + 4) + "+";
        String on = color ? ESC + "1;92m" : "";
        String off = color ? RESET : "";
        out.println(on + bar);
        out.println("|  " + text + "  |");
        out.println(bar + off);
    }

    /**
     * Centers text in a field of fixed width, truncating it if it is too long.
     *
     * @param text the text to center
     * @param width the field width
     * @return text padded with spaces to exactly the field width
     */
    private static String center(String text, int width) {
        String shown = text.length() > width ? text.substring(0, width) : text;
        int left = (width - shown.length()) / 2;
        return " ".repeat(left) + shown + " ".repeat(width - shown.length() - left);
    }
}