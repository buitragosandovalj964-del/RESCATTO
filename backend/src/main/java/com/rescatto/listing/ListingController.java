package com.rescatto.listing;

import com.rescatto.common.security.AuthenticatedUser;
import com.rescatto.common.web.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** El negocio gestiona SUS publicaciones. El dueño sale del token; el id de una ajena responde 404. */
@RestController
@RequestMapping("/api/businesses/me/listings")
@PreAuthorize("hasRole('BUSINESS')")
@RequiredArgsConstructor
public class ListingController {

    private final ListingService listingService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ListingResponse create(@AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ListingRequest request) {
        return listingService.create(actor.id(), request);
    }

    @GetMapping
    public PageResponse<ListingResponse> list(@AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return listingService.listMine(actor.id(), status, page, size);
    }

    @GetMapping("/{listingId}")
    public ListingResponse get(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID listingId) {
        return listingService.getMine(actor.id(), listingId);
    }

    @PutMapping("/{listingId}")
    public ListingResponse update(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID listingId,
            @Valid @RequestBody ListingRequest request) {
        return listingService.update(actor.id(), listingId, request);
    }

    @PostMapping("/{listingId}/publish")
    public ListingResponse publish(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID listingId) {
        return listingService.publish(actor.id(), listingId);
    }

    @PostMapping("/{listingId}/pause")
    public ListingResponse pause(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID listingId) {
        return listingService.pause(actor.id(), listingId);
    }

    @PostMapping("/{listingId}/cancel")
    public ListingResponse cancel(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID listingId,
            @Valid @RequestBody(required = false) CancelListingRequest request) {
        return listingService.cancelByOwner(actor.id(), listingId, request == null ? null : request.reason());
    }
}
