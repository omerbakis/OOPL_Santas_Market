package shop.account;

/** Holds the account identity shared by all roles. Subclasses define role-specific permissions. */
public abstract class User {
    /** Record ID. */
    private final int id;
    /** Full name shown in the menu. */
    private final String fullName;
    /** Stores the database ID and menu display name.
     * @param id Record ID.
     * @param fullName Full name shown in the menu.
     */
    protected User(int id, String fullName) {
        this.id = id;
        this.fullName = fullName;
    }
    /** Returns the user's permanent database ID.
     * @return The user's permanent database ID.
     */
    public int id() { return id; }
    /** Returns the name shown in the menu heading.
     * @return The name shown in the menu heading.
     */
    public String fullName() { return fullName; }
    /** Returns the role name for the current session.
     * @return The role name for the current session.
     */
    public abstract String role();
    /** Reports whether the role can manage products.
     * @return true if the user can manage products
     */
    public boolean canSell() { return false; }
    /** Reports whether the role can access administrative screens.
     * @return true if the user can access administrative screens
     */
    public boolean canReview() { return false; }
}
