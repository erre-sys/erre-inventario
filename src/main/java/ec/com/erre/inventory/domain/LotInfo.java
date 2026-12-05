package ec.com.erre.inventory.domain;

import java.time.LocalDate;

/**
 * What identifies a lot when it enters: its expiry date and, optionally, its code.
 *
 * @param code printed by the maker or given in the kitchen; null when it has none
 */
public record LotInfo(String code, LocalDate expiryDate) {

    public static final int CODE_MAX = 40;

    public LotInfo {
        if (expiryDate == null) {
            throw new IllegalArgumentException("A lot needs its expiry date");
        }
        Texts.checkOptional(code, CODE_MAX, "Lot code");
    }
}
