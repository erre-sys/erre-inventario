package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.infrastructure.in.rest.UnitPageResponse.PageMetadata;
import java.util.List;

/** One page of suppliers (contract: {@code SupplierPage}). */
record SupplierPageResponse(List<SupplierResponse> content, PageMetadata page) {

    static SupplierPageResponse from(ResultPage<Supplier> result) {
        return new SupplierPageResponse(
                result.content().stream().map(SupplierResponse::from).toList(),
                new PageMetadata(
                        result.size(), result.page(), result.totalElements(), result.totalPages()));
    }
}
