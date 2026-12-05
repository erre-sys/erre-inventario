package ec.com.erre.inventory.infrastructure.in.rest;

import ec.com.erre.inventory.domain.port.Payable;
import java.time.LocalDate;

/** What is owed to a supplier (contract: {@code Payable}). */
record PayableResponse(
        PurchaseResponse.SupplierRef supplier,
        int purchases,
        String balance,
        String overdue,
        LocalDate nextDueDate) {

    static PayableResponse from(Payable payable) {
        return new PayableResponse(
                new PurchaseResponse.SupplierRef(
                        payable.supplier().id(), payable.supplier().legalName()),
                payable.purchases(),
                Decimals.plain(Decimals.cents(payable.balance())),
                Decimals.plain(Decimals.cents(payable.overdue())),
                payable.nextDueDate());
    }
}
