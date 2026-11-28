package com.rescatto.reservation;

import com.rescatto.common.security.AuthenticatedUser;
import com.rescatto.common.web.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Reservas de las publicaciones del negocio y confirmación de la entrega con el código del cliente. */
@RestController
@RequestMapping("/api/businesses/me/reservations")
@PreAuthorize("hasRole('BUSINESS')")
@RequiredArgsConstructor
public class BusinessReservationController {

    private final ReservationService reservationService;

    @GetMapping
    public PageResponse<BusinessReservationResponse> list(@AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "false") boolean history,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return reservationService.listForBusiness(actor.id(), history, page, size);
    }

    @PostMapping("/{reservationId}/pickup")
    public BusinessReservationResponse confirmPickup(@AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID reservationId, @Valid @RequestBody PickupRequest request) {
        return reservationService.confirmPickup(actor.id(), reservationId, request.code());
    }
}
