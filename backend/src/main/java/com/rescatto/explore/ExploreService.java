package com.rescatto.explore;

import com.rescatto.business.BusinessType;
import com.rescatto.common.error.ApiException;
import com.rescatto.common.web.PageResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Búsqueda pública de excedentes. Valida y normaliza los filtros antes de consultar. */
@Service
@RequiredArgsConstructor
public class ExploreService {

    static final double DEFAULT_RADIUS_KM = 10;
    static final double MAX_RADIUS_KM = 50;
    static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_TEXT_LENGTH = 80;

    private final ExploreQueryRepository queryRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<PublicListingResponse> search(Double latitude, Double longitude, Double radiusKm, String text,
            Short categoryId, Boolean free, BigDecimal maxPrice, BusinessType businessType, Instant pickupFrom,
            Instant pickupTo, ExploreSort sort, int page, int size) {
        validateLocation(latitude, longitude);
        boolean hasLocation = latitude != null;
        if (sort == ExploreSort.DISTANCE && !hasLocation) {
            throw ApiException.badRequest("Para ordenar por distancia envía latitude y longitude.");
        }
        double radius = radiusKm == null ? DEFAULT_RADIUS_KM : radiusKm;
        if (radius <= 0 || radius > MAX_RADIUS_KM) {
            throw ApiException.badRequest("El radio debe estar entre 0 y " + (int) MAX_RADIUS_KM + " km.");
        }
        if (maxPrice != null && maxPrice.signum() < 0) {
            throw ApiException.badRequest("El precio máximo no puede ser negativo.");
        }
        if (pickupFrom != null && pickupTo != null && pickupTo.isBefore(pickupFrom)) {
            throw ApiException.badRequest("El rango de recogida es inválido.");
        }
        String cleanText = normalizeText(text);

        SearchCriteria criteria = new SearchCriteria(latitude, longitude, radius, cleanText, categoryId, free,
                maxPrice, businessType, pickupFrom, pickupTo,
                sort != null ? sort : (hasLocation ? ExploreSort.DISTANCE : ExploreSort.DEADLINE),
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));

        Instant now = clock.instant();
        List<PublicListingResponse> content = queryRepository.search(criteria, now);
        long total = queryRepository.count(criteria, now);
        return PageResponse.from(new PageImpl<>(content,
                PageRequest.of(criteria.page(), criteria.size()), total));
    }

    @Transactional(readOnly = true)
    public PublicListingResponse getVisible(UUID listingId, Double latitude, Double longitude) {
        validateLocation(latitude, longitude);
        return queryRepository.findVisibleById(listingId, latitude, longitude, clock.instant())
                .orElseThrow(() -> ApiException.notFound("Publicación no disponible."));
    }

    private static void validateLocation(Double latitude, Double longitude) {
        if ((latitude == null) != (longitude == null)) {
            throw ApiException.badRequest("Envía latitude y longitude juntas.");
        }
        if (latitude != null && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)) {
            throw ApiException.badRequest("La ubicación no es válida.");
        }
    }

    private static String normalizeText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.length() > MAX_TEXT_LENGTH ? trimmed.substring(0, MAX_TEXT_LENGTH) : trimmed;
    }
}
