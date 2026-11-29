package ec.com.erre.inventory.domain.port;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SupplierSearchTest {

    @Test
    void theFirstPageSortsByLegalName() {
        var search = SupplierSearch.firstPage();

        assertThat(search.page()).isZero();
        assertThat(search.size()).isEqualTo(UnitSearch.DEFAULT_SIZE);
        assertThat(search.sort()).isEqualTo(SupplierSort.LEGAL_NAME);
        assertThat(search.ascending()).isTrue();
    }

    @Test
    void aBlankTextDoesNotFilterAndANullSortIsByLegalName() {
        var search = new SupplierSearch(" ", null, 0, 10, null, true);

        assertThat(search.text()).isNull();
        assertThat(search.sort()).isEqualTo(SupplierSort.LEGAL_NAME);
    }

    @Test
    void thePageSizeIsLimited() {
        assertThatThrownBy(() -> new SupplierSearch(null, null, 0, 101, null, true))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SupplierSearch(null, null, -1, 10, null, true))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
