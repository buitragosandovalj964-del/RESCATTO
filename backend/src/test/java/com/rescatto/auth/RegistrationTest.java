package com.rescatto.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class RegistrationTest extends ApiTestBase {

    private ResultActions postRegister(Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(body)));
    }

    @Test
    void registersClientAndReturnsTokenWithoutExposingSecrets() throws Exception {
        Map<String, Object> body = auth.registerBody("CLIENT", "PERSON", null);

        postRegister(body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.role").value("CLIENT"))
                .andExpect(jsonPath("$.user.clientType").value("PERSON"))
                .andExpect(content().string(not(containsString("passwordHash"))))
                .andExpect(content().string(not(containsString("refreshToken"))));
    }

    @Test
    void refreshCookieIsHttpOnlyStrictAndScopedToAuthPath() throws Exception {
        postRegister(auth.registerBody("CLIENT", "PERSON", null))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("rescatto_refresh=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")));
    }

    @Test
    void storesBcryptPasswordAndOnlyTheHashOfTheRefreshToken() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        String passwordHash = jdbcTemplate.queryForObject(
                "SELECT password_hash FROM app_user WHERE id = ?", String.class, session.userId());
        assertThat(passwordHash).startsWith("$2").isNotEqualTo(AuthTestClient.PASSWORD);

        String storedTokenHash = jdbcTemplate.queryForObject(
                "SELECT token_hash FROM refresh_token WHERE user_id = ?", String.class, session.userId());
        assertThat(storedTokenHash).isNotEqualTo(session.refreshToken()).hasSize(64).matches("[0-9a-f]{64}");
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() throws Exception {
        Map<String, Object> body = auth.registerBody("CLIENT", "PERSON", null);
        postRegister(body).andExpect(status().isCreated());

        body.put("email", ((String) body.get("email")).toUpperCase());
        postRegister(body).andExpect(status().isConflict());
    }

    @Test
    void cannotRegisterAsAdmin() throws Exception {
        postRegister(auth.registerBody("ADMIN", null, null)).andExpect(status().isBadRequest());
    }

    @Test
    void requiresAcceptingTerms() throws Exception {
        Map<String, Object> body = auth.registerBody("CLIENT", "PERSON", null);
        body.put("acceptTerms", false);
        postRegister(body).andExpect(status().isBadRequest());

        body.remove("acceptTerms");
        postRegister(body).andExpect(status().isBadRequest());
    }

    @Test
    void validatesPasswordAndEmailAndReportsFieldErrors() throws Exception {
        Map<String, Object> body = auth.registerBody("CLIENT", "PERSON", null);
        body.put("password", "corta");
        body.put("email", "no-es-un-correo");

        postRegister(body)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void passwordMustContainLettersAndNumbers() throws Exception {
        Map<String, Object> body = auth.registerBody("CLIENT", "PERSON", null);
        body.put("password", "sololetrasaquí");
        postRegister(body).andExpect(status().isBadRequest());
    }

    @Test
    void organizationRequiresNameAndPersonRejectsOne() throws Exception {
        postRegister(auth.registerBody("CLIENT", "ORGANIZATION", null)).andExpect(status().isBadRequest());
        postRegister(auth.registerBody("CLIENT", "PERSON", "Nombre sobrante")).andExpect(status().isBadRequest());
        postRegister(auth.registerBody("CLIENT", "ORGANIZATION", "Banco de Alimentos Demo"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.clientType").value("ORGANIZATION"))
                .andExpect(jsonPath("$.user.organizationName").value("Banco de Alimentos Demo"));
    }

    @Test
    void businessAccountHasNoClientType() throws Exception {
        postRegister(auth.registerBody("BUSINESS", null, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("BUSINESS"))
                .andExpect(jsonPath("$.user.clientType").doesNotExist());

        postRegister(auth.registerBody("BUSINESS", "PERSON", null)).andExpect(status().isBadRequest());
    }

    @Test
    void clientTypeDefaultsToPerson() throws Exception {
        postRegister(auth.registerBody("CLIENT", null, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.clientType").value("PERSON"));
    }
}
