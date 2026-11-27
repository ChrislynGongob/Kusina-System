package restaurant;

import java.util.*;

/** Shared console formatting, aligned tables, input checks, and optional ANSI colors. */
public final class ConsoleUI {
    private static final int WIDTH = 76;
    private static final boolean ANSI = detectAnsi();
    private static String pendingFeedback;

    private ConsoleUI() { }

    public static final class InputClosedException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private static boolean detectAnsi() {
        if (System.getenv("NO_COLOR") != null || System.console() == null) return false;
        String term = System.getenv("TERM");
        if ("dumb".equalsIgnoreCase(term)) return false;
        return System.getenv("WT_SESSION") != null
                || "vscode".equalsIgnoreCase(System.getenv("TERM_PROGRAM"))
                || (term != null && (term.contains("xterm") || term.contains("color")));
    }

    /** Clears supported terminals, then scrolls plain terminals clear with blank lines. */
    public static void clearScreen() {
        if (ANSI) System.out.print("\u001B[H\u001B[2J");
        else System.out.print("\n".repeat(28));
        System.out.flush();
        if (pendingFeedback != null) {
            System.out.println(pendingFeedback);
            pendingFeedback = null;
        }
    }

    public static String prompt(Scanner input, String label) {
        while (true) {
            System.out.print(label + ": ");
            if (!input.hasNextLine()) throw new InputClosedException();
            String value = input.nextLine();
            if (containsControl(value)) {
                warningNow("Control characters are not allowed. Please enter plain text.");
                continue;
            }
            return value.trim();
        }
    }

    private static boolean containsControl(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isISOControl(value.charAt(i))) return true;
        }
        return false;
    }

    public static void header(String title, String subtitle) {
        System.out.println(color("KUSINA NI LOLA", "33;1") + "  |  " + color(title, "36;1"));
        if (subtitle != null && !subtitle.isBlank()) System.out.println(subtitle);
    }

    public static void section(String title) {
        System.out.println();
        System.out.println(color(title, "36;1"));
    }

    public static void menu(String title, String[][] options) {
        header(title, null);
        navigationList(options);
    }

    public static void navigationList(String[][] options) {
        for (String[] option : options) {
            System.out.printf("  [%s] %s%n", option[0], option[1]);
        }
        System.out.println();
    }

    /** Draws tables at a consistent width and right-aligns numeric columns. */
    public static void table(String[] headers, List<String[]> rows) {
        if (rows == null || rows.isEmpty()) {
            info("No records found.");
            return;
        }
        int[] widths = allocateWidths(headers, rows);
        boolean[] right = new boolean[headers.length];
        for (int i = 0; i < headers.length; i++) right[i] = numericColumn(headers[i]);

        printRule(widths);
        printRow(headers, widths, right, true);
        printRule(widths);
        for (String[] row : rows) printRow(row, widths, right, false);
        printRule(widths);
    }

    private static int[] allocateWidths(String[] headers, List<String[]> rows) {
        int columns = headers.length;
        int[] widths = new int[columns];
        int maxContent = Math.max(columns, WIDTH - (3 * columns) - 1);
        for (int i = 0; i < columns; i++) widths[i] = headers[i].length();
        for (String[] row : rows) {
            for (int i = 0; i < columns && i < row.length; i++) {
                widths[i] = Math.max(widths[i], Math.min(30, visible(row[i]).length()));
            }
        }
        int sum = Arrays.stream(widths).sum();
        while (sum > maxContent) {
            int widest = -1;
            for (int i = 0; i < columns; i++) {
                if (widest < 0 || widths[i] > widths[widest]) widest = i;
            }
            if (widest < 0 || widths[widest] <= 8) break;
            widths[widest]--;
            sum--;
        }
        while (sum < maxContent) {
            int narrowest = 0;
            for (int i = 1; i < columns; i++) {
                if (widths[i] < widths[narrowest]) narrowest = i;
            }
            widths[narrowest]++;
            sum++;
        }
        return widths;
    }

    private static boolean numericColumn(String header) {
        String name = header.toUpperCase(Locale.ROOT);
        return name.equals("ID") || name.equals("ORDER") || name.equals("QTY")
                || name.contains("QUANTITY") || name.contains("CAPACITY")
                || name.contains("PRICE") || name.contains("SUBTOTAL")
                || name.contains("TOTAL") || name.contains("SALES")
                || name.equals("VALUE") || name.contains("AMOUNT");
    }

    private static void printRule(int[] widths) {
        StringBuilder rule = new StringBuilder("+");
        for (int width : widths) rule.append(repeat('-', width + 2)).append('+');
        System.out.println(rule);
    }

    private static void printRow(String[] values, int[] widths, boolean[] right, boolean heading) {
        StringBuilder output = new StringBuilder("|");
        for (int i = 0; i < widths.length; i++) {
            String value = i < values.length ? values[i] : "";
            String text = fit(value, widths[i]);
            int padding = Math.max(0, widths[i] - visible(text).length());
            output.append(' ');
            if (right[i]) output.append(repeat(' ', padding)).append(text);
            else output.append(text).append(repeat(' ', padding));
            output.append(" |");
        }
        System.out.println(heading ? color(output.toString(), "1") : output.toString());
    }

    private static String fit(String value, int width) {
        String text = visible(value);
        if (text.length() <= width) return value;
        if (width <= 3) return text.substring(0, Math.min(width, text.length()));
        return text.substring(0, width - 3) + "...";
    }

    private static String visible(String value) {
        return value.replaceAll("\\u001B\\[[;\\d]*m", "");
    }

    public static String[] row(String... values) { return values; }
    public static void success(String message) { feedback("[OK] " + message, "32"); }
    public static void warning(String message) { feedback("[!] " + message, "33"); }
    public static void warningNow(String message) { System.out.println(color("[!] " + message, "33")); }
    public static void error(String message) { feedback("[ERROR] " + message, "31;1"); }
    public static void info(String message) { System.out.println(message); }
    public static String status(String value, String colorCode) { return color(value, colorCode); }
    public static String money(double value) { return String.format(Locale.ROOT, "PHP %,.2f", value); }

    private static String color(String value, String code) {
        return ANSI ? "\u001B[" + code + "m" + value + "\u001B[0m" : value;
    }

    private static void feedback(String message, String colorCode) {
        pendingFeedback = color(message, colorCode);
    }

    public static void flushFeedback() {
        if (pendingFeedback != null) {
            System.out.println(pendingFeedback);
            pendingFeedback = null;
        }
    }

    private static String repeat(char character, int count) {
        char[] chars = new char[Math.max(0, count)];
        Arrays.fill(chars, character);
        return new String(chars);
    }
}
