package shop.catalog;

/** The three product categories supported by the terminal and database. */
public enum Category {
    /** Home and furniture products. */
    HOME("Home and Furniture"),
    /** Stationery and office products. */
    OFFICE("Stationery and Office"),
    /** Electronic products. */
    ELECTRONICS("Electronics");
    /** Display name. */
    private final String label;
    /** Stores the category label used in the database.
     * @param label Display name.
     */
    Category(String label) { this.label = label; }
    /** Returns the category label shown to the user.
     * @return The category label shown to the user.
     */
    public String label() { return label; }
}
