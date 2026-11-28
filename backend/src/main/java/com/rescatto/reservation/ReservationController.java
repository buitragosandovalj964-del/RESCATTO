package com.rescatto.reservation;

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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Reservas del cliente. El cliente sale del token; una reserva ajena responde 404. */
@RestController
@RequestMapping("/api/reservations")
@PreAuthorize("hasRole('CLIENT')")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientReservationResponse reserve(@AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ReserveRequest request) {
        return reservationService.reserve(actor.id(), request);
    }

    /** {@code history=false}: activas (por recoger). {@code history=true}: recogidas, canceladas y vencidas. */
    @GetMapping
    public PageResponse<ClientReservationResponse> list(@AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "false") boolean history,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return reservationService.listMine(actor.id(), history, page, size);
    }

    @GetMapping("/{reservationId}")
    public ClientReservationResponse get(@AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID reservationId) {
        return reservationService.getMine(actor.id(), reservationId);
    }

    @PostMapping("/{reservationId}/cancel")
    public ClientReservationResponse cancel(@AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID reservationId) {
        return reservationService.cancelMine(actor.id(), reservationId);
    }
}
