package shop.ui;

/** Stores the selected language for the current terminal session. */
public final class Language {
    /** Whether this session uses English. */
    private static boolean english;
    /** Prevents instantiation. */
    private Language() {}

    /** Selects the language for this session.
     * @param selected true to select English */
    public static void selectEnglish(boolean selected) { english = selected; }

    /** Selects the message for the current language.
     * @param tr Turkish text
     * @param en English text
     * @return text in the selected language
     */
    public static String msg(String tr, String en) { return english ? en : tr; }

    /** Translates predefined category, status and role values for display.
     * @param value predefined application value
     * @return display value in the selected language
     */
    public static String term(String value) {
        return switch (value) {
            case "Home and Furniture" -> msg("Ev ve mobilya", "Home and Furniture");
            case "Stationery and Office" -> msg("Kırtasiye ve ofis", "Stationery and Office");
            case "Electronics" -> msg("Elektronik", "Electronics");
            case "new" -> msg("Yeni", "New");
            case "second-hand" -> msg("İkinci el", "Second-hand");
            case "Admin" -> msg("Yönetici", "Administrator");
            case "Customer" -> msg("Müşteri", "Customer");
            case "Seller" -> msg("Satıcı", "Seller");
            case "NONE" -> msg("Başvuru yok", "No application");
            case "PENDING" -> msg("Beklemede", "Pending");
            case "APPROVED" -> msg("Onaylandı", "Approved");
            case "REJECTED" -> msg("Reddedildi", "Rejected");
            case "DELIVERED" -> msg("Teslim edildi", "Delivered");
            case "COD" -> msg("Kapıda ödeme", "Cash on delivery");
            case "PERCENT" -> msg("Yüzde", "Percentage");
            case "FIXED" -> msg("Sabit tutar", "Fixed amount");
            default -> value;
        };
    }
}
