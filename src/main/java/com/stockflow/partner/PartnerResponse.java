package com.stockflow.partner;

import java.time.Instant;
import java.util.UUID;

public record PartnerResponse(
        UUID id,
        PartnerType type,
        String name,
        String email,
        String phone,
        boolean active,
        Instant createdAt,
        Instant updatedAt) {

    static PartnerResponse from(Partner partner) {
        return new PartnerResponse(partner.getId(), partner.getType(), partner.getName(),
                partner.getEmail(), partner.getPhone(), partner.isActive(),
                partner.getCreatedAt(), partner.getUpdatedAt());
    }
}
