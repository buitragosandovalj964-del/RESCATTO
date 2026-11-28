package com.rescatto.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

class RefreshTokenTest extends ApiTestBase {

    private int refreshStatus(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").cookie(AuthTestClient.refreshCookie(refreshToken)))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void refreshRotatesTheTokenAndIssuesANewAccessToken() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        MvcResult result = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(AuthTestClient.refreshCookie(session.refreshToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.id").value(session.userId().toString()))
                .andReturn();

        AuthTestClient.Session renewed = auth.toSession(session.email(), result);
        assertThat(renewed.refreshToken()).isNotEqualTo(session.refreshToken());
        // El token nuevo sí funciona.
        assertThat(refreshStatus(renewed.refreshToken())).isEqualTo(200);
    }

    @Test
    void reusingAnAlreadyRotatedTokenRevokesTheWholeFamily() throws Exception {
        AuthTestClient.Session first = auth.registerClient();

        MvcResult rotation = mockMvc.perform(post("/api/auth/refresh")
                        .cookie(AuthTestClient.refreshCookie(first.refreshToken())))
                .andExpect(status().isOk()).andReturn();
        String legitimateNewToken = auth.toSession(first.email(), rotation).refreshToken();

        // Un atacante (o una pestaña desincronizada) presenta el token viejo ya usado.
        assertThat(refreshStatus(first.refreshToken())).isEqualTo(401);

        // Consecuencia clave: el token nuevo, que era legítimo, también quedó revocado.
        assertThat(refreshStatus(legitimateNewToken)).isEqualTo(401);
    }

    @Test
    void reuseOfOneFamilyDoesNotAffectOtherSessionsOfTheSameUser() throws Exception {
        AuthTestClient.Session phone = auth.registerClient();
        AuthTestClient.Session laptop = auth.login(phone.email(), AuthTestClient.PASSWORD);

        assertThat(refreshStatus(phone.refreshToken())).isEqualTo(200);
        assertThat(refreshStatus(phone.refreshToken())).isEqualTo(401); // reutilización en el celular

        assertThat(refreshStatus(laptop.refreshToken())).isEqualTo(200); // el portátil sigue vivo
    }

    @Test
    void twoSimultaneousRefreshesWithTheSameTokenNeverBothSucceed() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        CountDownLatch startTogether = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> attempt = () -> {
                startTogether.await();
                return refreshStatus(session.refreshToken());
            };
            Future<Integer> first = pool.submit(attempt);
            Future<Integer> second = pool.submit(attempt);
            startTogether.countDown();

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 401);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void refreshWithoutCookieOrWithGarbageIsUnauthorizedAndClearsTheCookie() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        assertThat(refreshStatus("token-inventado")).isEqualTo(401);
    }

    @Test
    void expiredRefreshTokenIsRejected() throws Exception {
        AuthTestClient.Session session = auth.registerClient();
        jdbcTemplate.update("UPDATE refresh_token SET expires_at = now() - interval '1 minute' WHERE user_id = ?",
                session.userId());

        assertThat(refreshStatus(session.refreshToken())).isEqualTo(401);
    }

    @Test
    void logoutRevokesTheSessionAndClearsTheCookie() throws Exception {
        AuthTestClient.Session session = auth.registerClient();

        mockMvc.perform(post("/api/auth/logout").cookie(AuthTestClient.refreshCookie(session.refreshToken())))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        assertThat(refreshStatus(session.refreshToken())).isEqualTo(401);
    }

    @Test
    void logoutWithoutSessionIsHarmless() throws Exception {
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void suspendedUserCannotRefreshAndTheirSessionIsRevoked() throws Exception {
        AuthTestClient.Session session = auth.registerClient();
        jdbcTemplate.update("UPDATE app_user SET status = 'SUSPENDED' WHERE id = ?", session.userId());

        assertThat(refreshStatus(session.refreshToken())).isEqualTo(401);

        Integer activeTokens = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, session.userId());
        assertThat(activeTokens).isZero();
    }
}
