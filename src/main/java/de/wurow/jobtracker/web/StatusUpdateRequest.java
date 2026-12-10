package de.wurow.jobtracker.web;

import de.wurow.jobtracker.OfferStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusUpdateRequest(
        @NotNull OfferStatus status,
        @Size(max = 500) String notiz
) {
}
