package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ContactTest {

    @Test
    void everyFieldIsOptional() {
        assertThat(Contact.NONE.name()).isNull();
        assertThat(Contact.NONE.withPhone("+593 99 123 4567").phone())
                .isEqualTo("+593 99 123 4567");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "099-123-4567 ext", "123456789012345678901"})
    void aPhoneMustHaveSixToTwentyDigitsSpacesOrSigns(String phone) {
        assertThatThrownBy(() -> Contact.NONE.withPhone(phone))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Phone");
    }

    @Test
    void anEmailMustLookLikeAnAddress() {
        assertThatThrownBy(() -> Contact.NONE.withEmail("ventas"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Email");
        assertThat(Contact.NONE.withEmail("ventas@sanpedro.ec").email())
                .isEqualTo("ventas@sanpedro.ec");
    }

    @Test
    void aPresentTextCannotBeBlankNorTooLong() {
        assertThatThrownBy(() -> Contact.NONE.withName(" "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Contact.NONE.withAddress("a".repeat(Contact.ADDRESS_MAX + 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
