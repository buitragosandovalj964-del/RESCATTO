package com.rescatto.auth;

/** Resultado interno de autenticarse: cuerpo para el cliente + refresh token para la cookie. */
public record AuthSession(AuthResponse body, String refreshToken) {
}
