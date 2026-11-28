package com.rescatto.business;

import java.util.UUID;

/** Vista del admin: el negocio más los datos de su dueño y quién lo verificó. */
public record AdminBusinessResponse(
        BusinessResponse business,
        UUID ownerId,
        String ownerEmail,
        String ownerName,
        UUID verifiedBy) {

    public static AdminBusinessResponse from(Business business) {
        return new AdminBusinessResponse(BusinessResponse.from(business), business.getOwner().getId(),
                business.getOwner().getEmail(), business.getOwner().getFullName(), business.getVerifiedBy());
    }
}
