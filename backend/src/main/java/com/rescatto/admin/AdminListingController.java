package com.rescatto.admin;

import com.rescatto.listing.ListingResponse;
import com.rescatto.listing.ListingService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Moderación de publicaciones. Solo ADMIN. */
@RestController
@RequestMapping("/api/admin/listings")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminListingController {

    private final ListingService listingService;

    @PostMapping("/{listingId}/cancel")
    public ListingResponse cancel(@PathVariable UUID listingId, @Valid @RequestBody StatusReasonRequest request) {
        return listingService.cancelByAdmin(listingId, request.reason());
    }
}
