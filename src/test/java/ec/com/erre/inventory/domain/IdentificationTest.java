package ec.com.erre.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IdentificationTest {

    @ParameterizedTest
    @CsvSource({"RUC, 1790012345001", "CEDULA, 1712345678", "PASSPORT, AB123456", "PASSPORT, 9"})
    void aNumberWithTheFormatOfItsTypeIsAccepted(IdentificationType type, String number) {
        assertThat(new Identification(type, number).number()).isEqualTo(number);
    }

    @ParameterizedTest
    @CsvSource({
        "RUC, 1790012345",
        "RUC, 17900123450011",
        "RUC, 179001234500A",
        "CEDULA, 1790012345001",
        "CEDULA, 171234567",
        "PASSPORT, AB-123",
        "PASSPORT, ABCDEFGHIJ12345678901",
        "PASSPORT, ''"
    })
    void aNumberWithoutTheFormatOfItsTypeIsRefused(IdentificationType type, String number) {
        assertThatThrownBy(() -> new Identification(type, number))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("format of a " + type);
    }

    @ParameterizedTest
    @CsvSource({"PASSPORT, ab123, AB123"})
    void aPassportIsKeptInUpperCase(IdentificationType type, String typed, String kept) {
        assertThat(new Identification(type, typed).number()).isEqualTo(kept);
    }

    @ParameterizedTest
    @CsvSource({"RUC, 1790012345001, RUC 1790012345001"})
    void itReadsAsTypeAndNumber(IdentificationType type, String number, String text) {
        assertThat(new Identification(type, number)).hasToString(text);
    }
}
