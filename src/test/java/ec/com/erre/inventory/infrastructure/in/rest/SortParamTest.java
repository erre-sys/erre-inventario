package ec.com.erre.inventory.infrastructure.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SortParamTest {

    @Test
    void withoutDirectionItIsAscending() {
        assertThat(SortParam.parse("name")).isEqualTo(new SortParam("name", true));
    }

    @Test
    void theDirectionIsRead() {
        assertThat(SortParam.parse("legalName,asc")).isEqualTo(new SortParam("legalName", true));
        assertThat(SortParam.parse("kind,desc")).isEqualTo(new SortParam("kind", false));
    }
}
