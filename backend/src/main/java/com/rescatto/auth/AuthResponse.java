package com.rescatto.auth;

import com.rescatto.user.UserResponse;

/** Cuerpo de login/registro/refresh. El refresh token NO va aquí: viaja en cookie HttpOnly. */
public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
