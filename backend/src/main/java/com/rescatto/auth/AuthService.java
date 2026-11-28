package com.rescatto.auth;

import com.rescatto.common.error.ApiException;
import com.rescatto.common.security.JwtService;
import com.rescatto.user.ClientType;
import com.rescatto.user.Role;
import com.rescatto.user.User;
import com.rescatto.user.UserRepository;
import com.rescatto.user.UserResponse;
import com.rescatto.user.UserStatus;
import java.time.Clock;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso de autenticación: registro, login y renovación de sesión. */
@Service
public class AuthService {

    private static final String INVALID_CREDENTIALS = "Correo o contraseña incorrectos.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptService loginAttemptService;
    private final Clock clock;
    /** Hash de relleno: se compara aunque el correo no exista, para no revelarlo por el tiempo de respuesta. */
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
            RefreshTokenService refreshTokenService, LoginAttemptService loginAttemptService, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.loginAttemptService = loginAttemptService;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("rescatto-dummy-password");
    }

    @Transactional
    public AuthSession register(RegisterRequest request) {
        if (!Boolean.TRUE.equals(request.acceptTerms())) {
            throw ApiException.badRequest("Debes aceptar los términos y el tratamiento de datos para registrarte.");
        }
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Ya existe una cuenta con ese correo.");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        user.setRole(request.role().toRole());
        applyClientType(user, request);
        user.setTermsAcceptedAt(clock.instant());

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            // Dos registros simultáneos con el mismo correo: gana el índice único de la BD.
            throw ApiException.conflict("Ya existe una cuenta con ese correo.");
        }
        return startSession(user);
    }

    /** No es @Transactional a propósito: el fallo de credenciales no debe revertir nada ni retener conexión. */
    public AuthSession login(LoginRequest request, String clientIp) {
        String email = normalizeEmail(request.email());
        String attemptKey = LoginAttemptService.key(email, clientIp);
        loginAttemptService.assertNotLocked(attemptKey);

        User user = userRepository.findByEmail(email).orElse(null);
        String hashToCompare = user != null ? user.getPasswordHash() : dummyPasswordHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), hashToCompare);

        if (user == null || !passwordMatches) {
            loginAttemptService.recordFailure(attemptKey);
            throw ApiException.unauthorized(INVALID_CREDENTIALS);
        }
        loginAttemptService.reset(attemptKey);
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("Tu cuenta está suspendida. Contacta a soporte.");
        }
        return startSession(user);
    }

    /** Renueva la sesión con rotación del refresh token. Cualquier fallo es 401. */
    public AuthSession refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw ApiException.unauthorized("No hay una sesión activa.");
        }
        RefreshTokenService.RotatedToken rotated = refreshTokenService.rotate(rawRefreshToken);
        return buildSession(rotated.user(), rotated.rawToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.revokeFamilyOf(rawRefreshToken);
        }
    }

    private AuthSession startSession(User user) {
        return buildSession(user, refreshTokenService.startFamily(user.getId()));
    }

    private AuthSession buildSession(User user, String refreshToken) {
        String accessToken = jwtService.createAccessToken(user.getId(), user.getRole());
        AuthResponse body = new AuthResponse(accessToken, "Bearer", jwtService.accessTokenLifetimeSeconds(),
                UserResponse.from(user));
        return new AuthSession(body, refreshToken);
    }

    /** Reglas de tipo de cliente: solo CLIENT lo tiene; ORGANIZATION exige nombre. */
    private void applyClientType(User user, RegisterRequest request) {
        boolean hasOrganizationName = request.organizationName() != null && !request.organizationName().isBlank();
        if (user.getRole() != Role.CLIENT) {
            if (request.clientType() != null || hasOrganizationName) {
                throw ApiException.badRequest("El tipo de cliente y la organización solo aplican a cuentas de cliente.");
            }
            return;
        }
        ClientType type = request.clientType() != null ? request.clientType() : ClientType.PERSON;
        user.setClientType(type);
        if (type == ClientType.ORGANIZATION) {
            if (!hasOrganizationName) {
                throw ApiException.badRequest("El nombre de la organización es obligatorio.");
            }
            user.setOrganizationName(request.organizationName().trim());
        } else if (hasOrganizationName) {
            throw ApiException.badRequest("Solo las cuentas de organización llevan nombre de organización.");
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
