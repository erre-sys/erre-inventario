package ec.com.erre.inventory.domain.port;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SearchesTest {

    @Test
    void thePageIsZeroBasedAndTheSizeIsLimited() {
        assertThatCode(() -> Searches.checkPage(0, 1)).doesNotThrowAnyException();
        assertThatCode(() -> Searches.checkPage(3, Searches.MAX_SIZE)).doesNotThrowAnyException();
        assertThatThrownBy(() -> Searches.checkPage(-1, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Searches.checkPage(0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Searches.checkPage(0, Searches.MAX_SIZE + 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aBlankTextDoesNotFilter() {
        assertThat(Searches.text(null)).isNull();
        assertThat(Searches.text("  ")).isNull();
        assertThat(Searches.text(" huevo ")).isEqualTo(" huevo ");
    }
}
