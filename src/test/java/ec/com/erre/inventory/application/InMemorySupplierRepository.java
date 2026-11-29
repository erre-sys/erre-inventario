package ec.com.erre.inventory.application;

import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.Supplier;
import ec.com.erre.inventory.domain.port.ResultPage;
import ec.com.erre.inventory.domain.port.SupplierRepository;
import ec.com.erre.inventory.domain.port.SupplierSearch;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** A fake repository for the use case tests. Like the database, identifications are unique. */
class InMemorySupplierRepository implements SupplierRepository {

    private final Map<UUID, Supplier> suppliers = new LinkedHashMap<>();

    @Override
    public ResultPage<Supplier> search(SupplierSearch search) {
        var matching =
                suppliers.values().stream()
                        .sorted(Comparator.comparing(Supplier::legalName))
                        .toList();
        var from = Math.min(search.page() * search.size(), matching.size());
        var to = Math.min(from + search.size(), matching.size());
        return new ResultPage<>(
                matching.subList(from, to), search.page(), search.size(), matching.size());
    }

    @Override
    public Optional<Supplier> findById(UUID id) {
        return Optional.ofNullable(suppliers.get(id));
    }

    @Override
    public boolean existsByIdentification(Identification identification, UUID excludedId) {
        return suppliers.values().stream()
                .anyMatch(supplier ->
                        !supplier.id().equals(excludedId)
                                && supplier.identification().equals(identification));
    }

    @Override
    public Supplier save(Supplier supplier) {
        if (existsByIdentification(supplier.identification(), supplier.id())) {
            throw new IllegalStateException("Duplicated identification");
        }
        suppliers.put(supplier.id(), supplier);
        return supplier;
    }
}
