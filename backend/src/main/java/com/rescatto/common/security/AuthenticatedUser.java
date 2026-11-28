package com.rescatto.common.security;

import com.rescatto.user.Role;
import java.util.UUID;

/**
 * Identidad del actor autenticado, extraída del token. Es la ÚNICA fuente confiable
 * para saber quién hace la petición: los servicios nunca reciben el id del actor del cliente.
 */
public record AuthenticatedUser(UUID id, Role role) {
}
