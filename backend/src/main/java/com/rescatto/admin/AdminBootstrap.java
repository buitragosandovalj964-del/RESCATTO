package com.rescatto.admin;

import com.rescatto.user.Role;
import com.rescatto.user.User;
import com.rescatto.user.UserRepository;
import java.time.Clock;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crea el primer ADMIN al arrancar, solo si se configuran RESCATTO_ADMIN_EMAIL y RESCATTO_ADMIN_PASSWORD
 * y todavía no existe ningún administrador. Nadie puede autoasignarse ADMIN por la API pública.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Value("${rescatto.admin-bootstrap.email:}")
    private String email;

    @Value("${rescatto.admin-bootstrap.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank() || userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        User admin = new User();
        admin.setEmail(email.trim().toLowerCase(Locale.ROOT));
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName("Administrador RESCATTO");
        admin.setRole(Role.ADMIN);
        admin.setTermsAcceptedAt(clock.instant());
        userRepository.save(admin);
        log.info("Se creó el administrador inicial {}", admin.getEmail());
    }
}
