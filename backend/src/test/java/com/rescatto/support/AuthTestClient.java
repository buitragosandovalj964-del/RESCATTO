package com.rescatto.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rescatto.auth.RefreshCookieFactory;
import com.rescatto.user.Role;
import com.rescatto.user.User;
import com.rescatto.user.UserRepository;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Ayudante de pruebas: crea cuentas y sesiones reales a través de la API. */
public class AuthTestClient {

    public static final String PASSWORD = "Clave1234";

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthTestClient(MockMvc mockMvc, ObjectMapper objectMapper, UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public record Session(String email, UUID userId, String accessToken, String refreshToken) {
        public String bearer() {
            return "Bearer " + accessToken;
        }
    }

    public static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.com";
    }

    public Session registerClient() throws Exception {
        return register(registerBody("CLIENT", "PERSON", null));
    }

    public Session registerOrganization() throws Exception {
        return register(registerBody("CLIENT", "ORGANIZATION", "Fundación Prueba"));
    }

    public Session registerBusiness() throws Exception {
        return register(registerBody("BUSINESS", null, null));
    }

    /** Crea un ADMIN directamente en la BD (por la API pública es imposible) y abre sesión. */
    public Session createAdmin() throws Exception {
        User admin = new User();
        admin.setEmail(uniqueEmail());
        admin.setPasswordHash(passwordEncoder.encode(PASSWORD));
        admin.setFullName("Admin de prueba");
        admin.setRole(Role.ADMIN);
        admin.setTermsAcceptedAt(Instant.now());
        userRepository.save(admin);
        return login(admin.getEmail(), PASSWORD);
    }

    public Map<String, Object> registerBody(String role, String clientType, String organizationName) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", uniqueEmail());
        body.put("password", PASSWORD);
        body.put("fullName", "Persona de Prueba");
        body.put("role", role);
        if (clientType != null) {
            body.put("clientType", clientType);
        }
        if (organizationName != null) {
            body.put("organizationName", organizationName);
        }
        body.put("acceptTerms", true);
        return body;
    }

    public Session register(Map<String, Object> body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return toSession((String) body.get("email"), result);
    }

    public Session login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return toSession(email, result);
    }

    public Session toSession(String email, MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        Cookie cookie = result.getResponse().getCookie(RefreshCookieFactory.COOKIE_NAME);
        return new Session(email, UUID.fromString(json.get("user").get("id").asText()),
                json.get("accessToken").asText(), cookie == null ? null : cookie.getValue());
    }

    public static Cookie refreshCookie(String value) {
        return new Cookie(RefreshCookieFactory.COOKIE_NAME, value);
    }
}
