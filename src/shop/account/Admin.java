package shop.account;

/** Represents an administrator with shopping and account-review permissions. */
public final class Admin extends Customer {
    /** Passes the account ID and display name to the superclass.
     * @param id Record ID.
     * @param fullName Full name shown in the menu.
     */
    public Admin(int id, String fullName) { super(id, fullName); }
    /** Returns the role label shown in the menu.
     * @return the role label
     */
    @Override
    public String role() { return "Admin"; }
    /** Enables the actions available to this role.
     * @return true for this role
     */
    @Override
    public boolean canReview() { return true; }
}
