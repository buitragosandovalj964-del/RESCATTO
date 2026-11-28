package com.rescatto.auth;

import com.rescatto.common.config.SecurityProperties;
import com.rescatto.common.error.ApiException;
import com.rescatto.user.User;
import com.rescatto.user.UserRepository;
import com.rescatto.user.UserStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh tokens rotativos con detección de reutilización.
 *
 * <p>Cada login abre una "familia". En cada renovación el token usado se revoca y se emite otro de
 * la misma familia. Si alguien presenta un token que ya fue rotado, se asume robo o carrera:
 * se revoca TODA la familia y hay que iniciar sesión de nuevo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String INVALID_SESSION = "La sesión no es válida. Inicia sesión de nuevo.";

    private final RefreshTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final SecurityProperties properties;
    private final Clock clock;

    /** Abre una familia nueva (login o registro) y devuelve el token en claro, que solo vive en la cookie. */
    @Transactional
    public String startFamily(UUID userId) {
        return issue(userId, UUID.randomUUID());
    }

    /**
     * Rota el token. {@code noRollbackFor}: al detectar reutilización revocamos la familia y lanzamos 401;
     * sin esto la transacción haría rollback y la revocación se perdería.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public RotatedToken rotate(String rawToken) {
        Instant now = clock.instant();
        RefreshToken current = tokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> ApiException.unauthorized(INVALID_SESSION));

        if (current.getRevokedAt() != null) {
            return reuseDetected(current, now);
        }
        if (!current.getExpiresAt().isAfter(now)) {
            throw ApiException.unauthorized(INVALID_SESSION);
        }
        // Revocación atómica: si dos peticiones llegan a la vez con el mismo token, solo una gana.
        if (tokenRepository.revokeIfActive(current.getId(), now) == 0) {
            return reuseDetected(current, now);
        }

        User user = userRepository.findById(current.getUserId())
                .orElseThrow(() -> ApiException.unauthorized(INVALID_SESSION));
        if (user.getStatus() == UserStatus.SUSPENDED) {
            tokenRepository.revokeFamily(current.getFamilyId(), now);
            throw ApiException.unauthorized(INVALID_SESSION);
        }
        return new RotatedToken(issue(user.getId(), current.getFamilyId()), user);
    }

    /** Cierra la sesión: revoca la familia del token presentado (si existe). */
    @Transactional
    public void revokeFamilyOf(String rawToken) {
        tokenRepository.findByTokenHash(hash(rawToken))
                .ifPresent(token -> tokenRepository.revokeFamily(token.getFamilyId(), clock.instant()));
    }

    private RotatedToken reuseDetected(RefreshToken token, Instant now) {
        log.warn("Reutilización de refresh token detectada para el usuario {}; se revoca la familia {}",
                token.getUserId(), token.getFamilyId());
        tokenRepository.revokeFamily(token.getFamilyId(), now);
        throw ApiException.unauthorized(INVALID_SESSION);
    }

    private String issue(UUID userId, UUID familyId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        Instant now = clock.instant();
        RefreshToken entity = new RefreshToken();
        entity.setUserId(userId);
        entity.setFamilyId(familyId);
        entity.setTokenHash(hash(rawToken));
        entity.setCreatedAt(now);
        entity.setExpiresAt(now.plus(Duration.ofDays(properties.refreshTokenDays())));
        tokenRepository.save(entity);
        return rawToken;
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no disponible", exception);
        }
    }

    /** Nuevo token en claro + el usuario dueño de la sesión. */
    public record RotatedToken(String rawToken, User user) {
    }
}
