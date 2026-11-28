package com.rescatto.auth;

import com.rescatto.user.Role;

/** Roles que una persona puede elegir al registrarse. ADMIN queda fuera a propósito. */
public enum RegisterRole {
    CLIENT(Role.CLIENT),
    BUSINESS(Role.BUSINESS);

    private final Role role;

    RegisterRole(Role role) {
        this.role = role;
    }

    public Role toRole() {
        return role;
    }
}
