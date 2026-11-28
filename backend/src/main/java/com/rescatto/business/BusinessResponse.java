package com.rescatto.business;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Vista de un negocio para su dueño y para el admin. */
public record BusinessResponse(
        UUID id,
        String name,
        String description,
        BusinessType businessType,
        String address,
        String neighborhood,
        String city,
        BigDecimal latitude,
        BigDecimal longitude,
        String phone,
        String openingHours,
        String imageUrl,
        VerificationStatus verificationStatus,
        String statusReason,
        Instant verifiedAt,
        Instant createdAt) {

    public static BusinessResponse from(Business business) {
        return new BusinessResponse(business.getId(), business.getName(), business.getDescription(),
                business.getBusinessType(), business.getAddress(), business.getNeighborhood(), business.getCity(),
                business.getLatitude(), business.getLongitude(), business.getPhone(), business.getOpeningHours(),
                business.getImageUrl(), business.getVerificationStatus(), business.getStatusReason(),
                business.getVerifiedAt(), business.getCreatedAt());
    }
}
