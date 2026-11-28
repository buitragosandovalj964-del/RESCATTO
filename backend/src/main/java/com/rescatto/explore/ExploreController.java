package com.rescatto.explore;

import com.rescatto.business.BusinessType;
import com.rescatto.common.web.PageResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Exploración pública (sin sesión): lista, mapa y detalle comparten esta misma búsqueda. */
@RestController
@RequestMapping("/api/public/listings")
@RequiredArgsConstructor
public class ExploreController {

    private final ExploreService exploreService;

    @GetMapping
    public PageResponse<PublicListingResponse> search(
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false, name = "q") String text,
            @RequestParam(required = false) Short categoryId,
            @RequestParam(required = false) Boolean free,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) BusinessType businessType,
            @RequestParam(required = false) Instant pickupFrom,
            @RequestParam(required = false) Instant pickupTo,
            @RequestParam(required = false) ExploreSort sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return exploreService.search(latitude, longitude, radiusKm, text, categoryId, free, maxPrice, businessType,
                pickupFrom, pickupTo, sort, page, size);
    }

    @GetMapping("/{listingId}")
    public PublicListingResponse get(@PathVariable UUID listingId,
            @RequestParam(required = false) Double latitude, @RequestParam(required = false) Double longitude) {
        return exploreService.getVisible(listingId, latitude, longitude);
    }
}
