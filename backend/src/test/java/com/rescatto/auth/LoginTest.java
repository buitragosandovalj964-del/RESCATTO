package com.rescatto.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class LoginTest extends ApiTestBase {

    private ResultActions postLogin(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password))));
    }

    @Test
    void logsInWithValidCredentialsIgnoringEmailCase() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        postLogin(session.email().toUpperCase(), AuthTestClient.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(session.userId().toString()));
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameResponse() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        String wrongPassword = postLogin(session.email(), "OtraClave999")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknownEmail = postLogin(AuthTestClient.uniqueEmail(), "OtraClave999")
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(wrongPassword).isEqualTo(unknownEmail);
    }

    @Test
    void locksAfterTooManyFailedAttemptsEvenWithTheCorrectPassword() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        for (int attempt = 0; attempt < 5; attempt++) {
            postLogin(session.email(), "ClaveIncorrecta1").andExpect(status().isUnauthorized());
        }
        postLogin(session.email(), AuthTestClient.PASSWORD).andExpect(status().isTooManyRequests());
    }

    @Test
    void successfulLoginResetsTheFailureCounter() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        for (int round = 0; round < 3; round++) {
            for (int attempt = 0; attempt < 4; attempt++) {
                postLogin(session.email(), "ClaveIncorrecta1").andExpect(status().isUnauthorized());
            }
            postLogin(session.email(), AuthTestClient.PASSWORD).andExpect(status().isOk());
        }
    }

    @Test
    void suspendedAccountCannotLogIn() throws Exception {
        AuthTestClient.Session session = auth.registerClient();
        jdbcTemplate.update("UPDATE app_user SET status = 'SUSPENDED' WHERE id = ?", session.userId());

        postLogin(session.email(), AuthTestClient.PASSWORD).andExpect(status().isForbidden());
    }

    @Test
    void validatesRequiredFields() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
