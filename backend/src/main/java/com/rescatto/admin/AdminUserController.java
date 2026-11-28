package com.rescatto.admin;

import com.rescatto.common.security.AuthenticatedUser;
import com.rescatto.user.NoShowRestrictionService;
import com.rescatto.user.UserResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Operaciones de administración sobre usuarios. Solo rol ADMIN. */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final NoShowRestrictionService restrictionService;

    @PostMapping("/{userId}/restriction/lift")
    public UserResponse liftRestriction(@PathVariable UUID userId,
            @AuthenticationPrincipal AuthenticatedUser admin) {
        return restrictionService.liftRestriction(userId, admin.id());
    }
}
