package ec.com.erre.inventory.domain.port;

import ec.com.erre.inventory.domain.Identification;
import ec.com.erre.inventory.domain.Supplier;
import java.util.Optional;
import java.util.UUID;

/** What the domain needs to store and read suppliers. Implemented by the infrastructure. */
public interface SupplierRepository {

    ResultPage<Supplier> search(SupplierSearch search);

    Optional<Supplier> findById(UUID id);

    /** True if a supplier other than {@code excludedId} (may be null) has this identification. */
    boolean existsByIdentification(Identification identification, UUID excludedId);

    /** Creates the supplier, or updates an existing one. */
    Supplier save(Supplier supplier);
}
