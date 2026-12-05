package shop.account;

/** Represents a customer with access to shopping operations. */
public class Customer extends User {
    /** Passes the account ID and display name to the superclass.
     * @param id Record ID.
     * @param fullName Full name shown in the menu.
     */
    public Customer(int id, String fullName) { super(id, fullName); }
    /** Returns the role label shown in the menu.
     * @return the role label
     */
    @Override
    public String role() { return "Customer"; }
}
