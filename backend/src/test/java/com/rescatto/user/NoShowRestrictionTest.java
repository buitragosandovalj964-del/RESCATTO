package com.rescatto.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.common.error.ApiException;
import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

/** Regla R8: 3 inasistencias => restricción temporal de 7 días, levantable por un admin con auditoría. */
class NoShowRestrictionTest extends ApiTestBase {

    @Autowired
    private NoShowRestrictionService restrictionService;

    private User reload(UUID userId) {
        return userRepository.findById(userId).orElseThrow();
    }

    @Test
    void firstTwoNoShowsOnlyCountThirdRestrictsForSevenDays() throws Exception {
        UUID clientId = auth.registerClient().userId();

        restrictionService.registerNoShow(clientId);
        restrictionService.registerNoShow(clientId);
        User afterTwo = reload(clientId);
        assertThat(afterTwo.getNoShowCount()).isEqualTo(2);
        assertThat(afterTwo.getRestrictedUntil()).isNull();

        restrictionService.registerNoShow(clientId);
        User afterThree = reload(clientId);
        assertThat(afterThree.getNoShowCount()).isZero(); // el contador vuelve a 0 al restringir
        assertThat(afterThree.getRestrictedUntil())
                .isBetween(Instant.now().plus(Duration.ofDays(7)).minusSeconds(30),
                        Instant.now().plus(Duration.ofDays(7)).plusSeconds(30));
    }

    @Test
    void restrictedClientCannotReserveButRestrictionExpiresOnItsOwn() throws Exception {
        UUID clientId = auth.registerClient().userId();
        for (int i = 0; i < 3; i++) {
            restrictionService.registerNoShow(clientId);
        }
        User restricted = reload(clientId);

        assertThatThrownBy(() -> restrictionService.assertCanReserve(restricted))
                .isInstanceOf(ApiException.class)
                .extracting(error -> ((ApiException) error).getStatus().value()).isEqualTo(403);

        assertThat(restricted.isRestrictedAt(Instant.now().plus(Duration.ofDays(7)).plusSeconds(60))).isFalse();
    }

    @Test
    void concurrentNoShowsAreNotLost() throws Exception {
        UUID clientId = auth.registerClient().userId();
        int total = 10;

        ExecutorService pool = Executors.newFixedThreadPool(total);
        try {
            CountDownLatch startTogether = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < total; i++) {
                futures.add(pool.submit(() -> {
                    startTogether.await();
                    restrictionService.registerNoShow(clientId);
                    return null;
                }));
            }
            startTogether.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        // 10 inasistencias con límite 3: 3 ciclos completos + 1 sobrante. Sin bloqueo se perderían cuentas.
        User result = reload(clientId);
        assertThat(result.getNoShowCount()).isEqualTo(1);
        assertThat(result.getRestrictedUntil()).isNotNull();
    }

    @Test
    void adminLiftsRestrictionAndTheActionIsAudited() throws Exception {
        UUID clientId = auth.registerClient().userId();
        for (int i = 0; i < 3; i++) {
            restrictionService.registerNoShow(clientId);
        }
        Instant restrictedUntil = reload(clientId).getRestrictedUntil();
        AuthTestClient.Session admin = auth.createAdmin();

        mockMvc.perform(post("/api/admin/users/" + clientId + "/restriction/lift")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.restrictedUntil").doesNotExist());

        assertThat(reload(clientId).getRestrictedUntil()).isNull();
        restrictionService.assertCanReserve(reload(clientId)); // ya no lanza

        List<Map<String, Object>> log = jdbcTemplate.queryForList(
                "SELECT lifted_by, lifted_at, restricted_until_before FROM restriction_lift_log WHERE user_id = ?",
                clientId);
        assertThat(log).hasSize(1);
        assertThat(log.get(0).get("lifted_by")).isEqualTo(admin.userId());
        assertThat(log.get(0).get("lifted_at")).isNotNull();
        assertThat(((java.sql.Timestamp) log.get(0).get("restricted_until_before")).toInstant())
                .isCloseTo(restrictedUntil, org.assertj.core.api.Assertions.within(1, java.time.temporal.ChronoUnit.MILLIS));
    }

    @Test
    void liftingAClientWithoutRestrictionIsAConflictAndLeavesNoLog() throws Exception {
        UUID clientId = auth.registerClient().userId();
        AuthTestClient.Session admin = auth.createAdmin();

        mockMvc.perform(post("/api/admin/users/" + clientId + "/restriction/lift")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isConflict());

        Integer logs = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM restriction_lift_log WHERE user_id = ?", Integer.class, clientId);
        assertThat(logs).isZero();
    }

    @Test
    void nonAdminCannotLiftARestriction() throws Exception {
        UUID clientId = auth.registerClient().userId();
        for (int i = 0; i < 3; i++) {
            restrictionService.registerNoShow(clientId);
        }
        AuthTestClient.Session otherClient = auth.registerClient();

        mockMvc.perform(post("/api/admin/users/" + clientId + "/restriction/lift")
                        .header(HttpHeaders.AUTHORIZATION, otherClient.bearer()))
                .andExpect(status().isForbidden());
        assertThat(reload(clientId).getRestrictedUntil()).isNotNull();
    }
}
