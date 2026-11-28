package com.rescatto.admin;

import com.rescatto.business.AdminBusinessResponse;
import com.rescatto.business.BusinessVerificationService;
import com.rescatto.business.VerificationStatus;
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

/** Cola de verificación y moderación de negocios. Solo ADMIN. */
@RestController
@RequestMapping("/api/admin/businesses")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminBusinessController {

    private final BusinessVerificationService verificationService;

    @GetMapping
    public PageResponse<AdminBusinessResponse> list(@RequestParam(required = false) VerificationStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return verificationService.list(status, page, size);
    }

    @GetMapping("/{businessId}")
    public AdminBusinessResponse get(@PathVariable UUID businessId) {
        return verificationService.get(businessId);
    }

    @PostMapping("/{businessId}/verify")
    public AdminBusinessResponse verify(@PathVariable UUID businessId,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return verificationService.verify(businessId, admin.id());
    }

    @PostMapping("/{businessId}/reject")
    public AdminBusinessResponse reject(@PathVariable UUID businessId,
            @AuthenticationPrincipal AuthenticatedUser admin, @Valid @RequestBody StatusReasonRequest request) {
        return verificationService.reject(businessId, admin.id(), request.reason());
    }

    @PostMapping("/{businessId}/suspend")
    public AdminBusinessResponse suspend(@PathVariable UUID businessId,
            @AuthenticationPrincipal AuthenticatedUser admin, @Valid @RequestBody StatusReasonRequest request) {
        return verificationService.suspend(businessId, admin.id(), request.reason());
    }

    @PostMapping("/{businessId}/reactivate")
    public AdminBusinessResponse reactivate(@PathVariable UUID businessId,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return verificationService.reactivate(businessId, admin.id());
    }
}
