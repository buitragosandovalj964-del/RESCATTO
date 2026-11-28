package com.rescatto.business;

import com.rescatto.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** El negocio gestiona su propio establecimiento. Rutas "/me": no hay id que manipular. */
@RestController
@RequestMapping("/api/businesses/me")
@PreAuthorize("hasRole('BUSINESS')")
@RequiredArgsConstructor
public class BusinessController {

    private final BusinessService businessService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BusinessResponse register(@AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody BusinessRequest request) {
        return businessService.register(actor.id(), request);
    }

    @GetMapping
    public BusinessResponse getMine(@AuthenticationPrincipal AuthenticatedUser actor) {
        return businessService.getMine(actor.id());
    }

    @PutMapping
    public BusinessResponse updateMine(@AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody BusinessRequest request) {
        return businessService.updateMine(actor.id(), request);
    }
}
