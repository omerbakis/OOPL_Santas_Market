package shop.account;

/** Represents a seller with shopping and inventory management permissions. */
public final class Seller extends Customer {
    /** Passes the account ID and display name to the superclass.
     * @param id Record ID.
     * @param fullName Full name shown in the menu.
     */
    public Seller(int id, String fullName) { super(id, fullName); }
    /** Returns the role label shown in the menu.
     * @return the role label
     */
    @Override
    public String role() { return "Seller"; }
    /** Enables the actions available to this role.
     * @return true for this role
     */
    @Override
    public boolean canSell() { return true; }
}
