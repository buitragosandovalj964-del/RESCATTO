package com.rescatto.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.common.config.SecurityProperties;
import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class RolesAndIsolationTest extends ApiTestBase {

    @Autowired
    private SecurityProperties securityProperties;

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(securityProperties.jwtSecret().getBytes(StandardCharsets.UTF_8));
    }

    private String tokenFor(UUID userId, String role, Date expiration, SecretKey key) {
        return Jwts.builder().subject(userId.toString()).claim("role", role)
                .issuedAt(new Date(System.currentTimeMillis() - 60_000)).expiration(expiration)
                .signWith(key).compact();
    }

    // ---------- Autenticación de rutas ----------

    @Test
    void protectedRouteWithoutTokenIs401InProblemDetailFormat() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        AuthTestClient.Session session = auth.registerClient();
        String expired = tokenFor(session.userId(), "CLIENT", new Date(System.currentTimeMillis() - 1_000), signingKey());

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        AuthTestClient.Session session = auth.registerClient();
        SecretKey attackerKey = Keys.hmacShaKeyFor("otra-clave-de-atacante-otra-clave-0123456789".getBytes(StandardCharsets.UTF_8));
        String forged = tokenFor(session.userId(), "ADMIN", new Date(System.currentTimeMillis() + 600_000), attackerKey);

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unsignedTokenWithAlgNoneIsRejected() throws Exception {
        AuthTestClient.Session session = auth.registerClient();
        String header = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String payload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + session.userId() + "\",\"role\":\"ADMIN\"}").getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + header + "." + payload + "."))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshCookieDoesNotAuthenticateApiCalls() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        mockMvc.perform(get("/api/users/me").cookie(AuthTestClient.refreshCookie(session.refreshToken())))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Roles ----------

    @Test
    void onlyAdminsCanUseAdminEndpoints() throws Exception {
        String path = "/api/admin/users/" + UUID.randomUUID() + "/restriction/lift";
        AuthTestClient.Session client = auth.registerClient();
        AuthTestClient.Session business = auth.registerBusiness();

        mockMvc.perform(post(path)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, client.bearer()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, business.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminPassesTheRoleCheck() throws Exception {
        AuthTestClient.Session admin = auth.createAdmin();
        // El usuario no existe: llegar a 404 (y no a 403) prueba que el rol ADMIN fue aceptado.
        mockMvc.perform(post("/api/admin/users/" + UUID.randomUUID() + "/restriction/lift")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void roleComesFromTheSignedTokenNotFromTheRequest() throws Exception {
        AuthTestClient.Session client = auth.registerClient();

        // Un cliente no puede "declararse" admin con cabeceras o parámetros.
        mockMvc.perform(post("/api/admin/users/" + UUID.randomUUID() + "/restriction/lift?role=ADMIN")
                        .header(HttpHeaders.AUTHORIZATION, client.bearer())
                        .header("X-Role", "ADMIN"))
                .andExpect(status().isForbidden());
    }

    // ---------- Aislamiento entre usuarios ----------

    @Test
    void eachUserOnlySeesAndEditsTheirOwnProfile() throws Exception {
        AuthTestClient.Session userA = auth.registerClient();
        AuthTestClient.Session userB = auth.registerClient();

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, userA.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userA.userId().toString()))
                .andExpect(jsonPath("$.email").value(userA.email()));

        // A edita su perfil e intenta colar el id de B: el id del cuerpo se ignora, manda el token.
        mockMvc.perform(put("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, userA.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Nombre Nuevo de A", "id", userB.userId().toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nombre Nuevo de A"))
                .andExpect(jsonPath("$.id").value(userA.userId().toString()));

        String nameOfB = jdbcTemplate.queryForObject(
                "SELECT full_name FROM app_user WHERE id = ?", String.class, userB.userId());
        assertThat(nameOfB).isEqualTo("Persona de Prueba");
    }

    @Test
    void profileUpdateCannotChangeEmailRoleOrStatus() throws Exception {
        AuthTestClient.Session client = auth.registerClient();

        mockMvc.perform(put("/api/users/me")
                        .header(HttpHeaders.AUTHORIZATION, client.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Sigo Siendo Cliente", "role", "ADMIN",
                                "email", "otro@test.com", "status", "ACTIVE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.email").value(client.email()));
    }

    @Test
    void profileValidationAndOrganizationRules() throws Exception {
        AuthTestClient.Session organization = auth.registerOrganization();
        AuthTestClient.Session person = auth.registerClient();

        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, organization.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Representante"))))
                .andExpect(status().isBadRequest()); // una organización conserva su nombre

        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, person.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Persona", "organizationName", "No aplica"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/users/me").header(HttpHeaders.AUTHORIZATION, person.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", " "))))
                .andExpect(status().isBadRequest());
    }
}
