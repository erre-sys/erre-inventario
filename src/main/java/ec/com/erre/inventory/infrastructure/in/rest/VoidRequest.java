package ec.com.erre.inventory.infrastructure.in.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /purchases/{id}/void} (contract: {@code VoidInput}). */
record VoidRequest(
        @NotBlank(message = "{field.required}") @Size(max = 200, message = "{note.invalid}")
                String reason) {}
