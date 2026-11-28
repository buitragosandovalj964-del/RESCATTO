package com.rescatto.user;

import com.rescatto.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Perfil del usuario autenticado. El id sale SIEMPRE del token, nunca de la petición. */
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public UserResponse getMyProfile(@AuthenticationPrincipal AuthenticatedUser actor) {
        return userService.getProfile(actor.id());
    }

    @PutMapping
    public UserResponse updateMyProfile(@AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(actor.id(), request);
    }
}
