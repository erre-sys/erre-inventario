package ec.com.erre.inventory.domain;

import java.util.regex.Pattern;

/**
 * How to reach a supplier. Every field is optional (null), but a present one cannot be blank.
 *
 * @param name the person to talk to
 * @param phone digits, spaces and {@code + ( ) -}, from 6 to 20 characters
 * @param email a basic address check; the REST layer checks the full format
 */
public record Contact(String name, String phone, String email, String address) {

    public static final int NAME_MAX = 80;
    public static final int EMAIL_MAX = 120;
    public static final int ADDRESS_MAX = 200;
    public static final Contact NONE = new Contact(null, null, null, null);

    private static final Pattern PHONE = Pattern.compile("\\+?[0-9 ()-]{6,20}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+");

    public Contact {
        Texts.checkOptional(name, NAME_MAX, "Contact name");
        Texts.checkOptional(email, EMAIL_MAX, "Email");
        Texts.checkOptional(address, ADDRESS_MAX, "Address");
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw new IllegalArgumentException("Phone must have 6 to 20 digits, spaces or + ( ) -");
        }
        if (email != null && !EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("Email is not an address");
        }
    }

    public Contact withName(String newName) {
        return new Contact(newName, phone, email, address);
    }

    public Contact withPhone(String newPhone) {
        return new Contact(name, newPhone, email, address);
    }

    public Contact withEmail(String newEmail) {
        return new Contact(name, phone, newEmail, address);
    }

    public Contact withAddress(String newAddress) {
        return new Contact(name, phone, email, newAddress);
    }
}
