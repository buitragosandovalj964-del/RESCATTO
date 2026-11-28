package com.rescatto.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Expiración automática: se dispara a mano con datos controlados (el planificador está desactivado en pruebas). */
class ReservationExpirationTest extends ApiTestBase {

    @Autowired
    private ReservationExpirationService expirationService;

    @Autowired
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    private Map<String, Object> farWindow(Object... extra) {
        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("pickupStart", Instant.now().plus(Duration.ofHours(3)));
        overrides.put("pickupDeadline", Instant.now().plus(Duration.ofHours(6)));
        for (int index = 0; index < extra.length; index += 2) {
            overrides.put((String) extra[index], extra[index + 1]);
        }
        return overrides;
    }

    private UUID reserve(AuthTestClient.Session client, UUID listingId, int quantity) throws Exception {
        mockMvc.perform(post("/api/reservations").header(HttpHeaders.AUTHORIZATION, client.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("listingId", listingId.toString(), "quantity", quantity))))
                .andExpect(status().isCreated());
        return jdbcTemplate.queryForObject("SELECT id FROM reservation WHERE listing_id = ? AND client_id = ? "
                + "ORDER BY created_at DESC LIMIT 1", UUID.class, listingId, client.userId());
    }

    private void pickUp(AuthTestClient.Session owner, UUID reservationId) throws Exception {
        String code = jdbcTemplate.queryForObject("SELECT pickup_code FROM reservation WHERE id = ?", String.class,
                reservationId);
        mockMvc.perform(post("/api/businesses/me/reservations/" + reservationId + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("code", code))))
                .andExpect(status().isOk());
    }

    private void windowEnded(UUID listingId) {
        jdbcTemplate.update("UPDATE food_listing SET pickup_start = now() - interval '5 hours', "
                + "pickup_deadline = now() - interval '1 minute' WHERE id = ?", listingId);
    }

    private String reservationStatus(UUID id) {
        return jdbcTemplate.queryForObject("SELECT status FROM reservation WHERE id = ?", String.class, id);
    }

    private String listingStatus(UUID id) {
        return jdbcTemplate.queryForObject("SELECT status FROM food_listing WHERE id = ?", String.class, id);
    }

    private int noShows(AuthTestClient.Session client) {
        return jdbcTemplate.queryForObject("SELECT no_show_count FROM app_user WHERE id = ?", Integer.class,
                client.userId());
    }

    private int notifications(UUID userId, String type) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM notification WHERE user_id = ? AND type = ?",
                Integer.class, userId, type);
    }

    @Test
    void anUnclaimedReservationExpiresAndCountsAsANoShow() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserve(client, listingId, 2);
        windowEnded(listingId);

        expirationService.runOnce();

        assertThat(reservationStatus(reservationId)).isEqualTo("EXPIRED");
        assertThat(noShows(client)).isEqualTo(1);
        assertThat(notifications(client.userId(), "RESERVATION_EXPIRED")).isEqualTo(1);
        // Sin reservas por recoger y con unidades sin vender: la publicación termina EXPIRED.
        assertThat(listingStatus(listingId)).isEqualTo("EXPIRED");
        assertThat(notifications(owner.userId(), "LISTING_FINISHED")).isEqualTo(1);
    }

    @Test
    void runningItAgainDoesNotDuplicateAnything() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        AuthTestClient.Session client = auth.registerClient();
        reserve(client, listingId, 1);
        windowEnded(listingId);

        // Al menos la reserva y la publicación de esta prueba (la BD se comparte: puede haber sobrantes de otras).
        assertThat(expirationService.runOnce()).isGreaterThanOrEqualTo(2);
        assertThat(expirationService.runOnce()).isZero(); // la segunda pasada ya no encuentra nada pendiente

        assertThat(noShows(client)).isEqualTo(1);
        assertThat(notifications(client.userId(), "RESERVATION_EXPIRED")).isEqualTo(1);
        assertThat(notifications(owner.userId(), "LISTING_FINISHED")).isEqualTo(1);
    }

    /**
     * Determinista: una segunda instancia que ya leyó la lista "pendientes" procesa la MISMA reserva
     * después de que la primera la expiró. Al volver a bloquearla debe ver que ya no está CONFIRMED y no hacer nada.
     */
    @Test
    void processingTheSameReservationTwiceIsANoOpTheSecondTime() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserve(client, listingId, 1);
        windowEnded(listingId);
        Instant now = Instant.now();
        var transaction = new org.springframework.transaction.support.TransactionTemplate(transactionManager);

        boolean first = Boolean.TRUE.equals(transaction.execute(status -> expirationService.expireReservation(reservationId, now)));
        boolean second = Boolean.TRUE.equals(transaction.execute(status -> expirationService.expireReservation(reservationId, now)));

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(noShows(client)).isEqualTo(1);
        assertThat(notifications(client.userId(), "RESERVATION_EXPIRED")).isEqualTo(1);
    }

    @Test
    void severalInstancesRunningAtTheSameTimeCountTheNoShowOnlyOnce() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        AuthTestClient.Session client = auth.registerClient();
        reserve(client, listingId, 1);
        windowEnded(listingId);

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int instance = 0; instance < 4; instance++) {
            tasks.add(() -> expirationService.runOnce());
        }
        runConcurrently(tasks);

        assertThat(noShows(client)).isEqualTo(1);
        assertThat(notifications(owner.userId(), "LISTING_FINISHED")).isEqualTo(1);
        assertThat(listingStatus(listingId)).isEqualTo("EXPIRED");
    }

    @Test
    void threeNoShowsRestrictTheClientForSevenDaysAndNotifyThem() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        for (int index = 0; index < 3; index++) {
            UUID listingId = createActiveListing(owner, farWindow());
            reserve(client, listingId, 1);
            windowEnded(listingId);
        }

        expirationService.runOnce();

        assertThat(noShows(client)).isZero(); // el contador vuelve a 0 al restringir (R8)
        Instant restrictedUntil = jdbcTemplate.queryForObject("SELECT restricted_until FROM app_user WHERE id = ?",
                java.sql.Timestamp.class, client.userId()).toInstant();
        assertThat(restrictedUntil).isBetween(Instant.now().plus(Duration.ofDays(7)).minusSeconds(60),
                Instant.now().plus(Duration.ofDays(7)).plusSeconds(60));
        assertThat(notifications(client.userId(), "RESTRICTION_APPLIED")).isEqualTo(1);

        UUID another = createActiveListing(owner, farWindow());
        mockMvc.perform(post("/api/reservations").header(HttpHeaders.AUTHORIZATION, client.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("listingId", another.toString(), "quantity", 1))))
                .andExpect(status().isForbidden());
    }

    @Test
    void aListingSoldAndPickedUpCompletesButOneWithAnExpiredReservationDoesNot() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();

        // Se vendió todo y se recogió todo -> COMPLETED (ya al recoger la última).
        UUID allPicked = createActiveListing(owner, farWindow("quantity", 2));
        pickUp(owner, reserve(auth.registerClient(), allPicked, 1));
        pickUp(owner, reserve(auth.registerClient(), allPicked, 1));
        assertThat(listingStatus(allPicked)).isEqualTo("COMPLETED");

        // Se vendió todo pero una reserva no se recogió -> EXPIRED al vencer la ventana.
        UUID partial = createActiveListing(owner, farWindow("quantity", 2));
        pickUp(owner, reserve(auth.registerClient(), partial, 1));
        UUID abandoned = reserve(auth.registerClient(), partial, 1);
        windowEnded(partial);
        expirationService.runOnce();

        assertThat(reservationStatus(abandoned)).isEqualTo("EXPIRED");
        assertThat(listingStatus(partial)).isEqualTo("EXPIRED");
        assertThat(jdbcTemplate.queryForObject("SELECT message FROM notification WHERE listing_id = ? "
                + "AND type = 'LISTING_FINISHED'", String.class, partial)).contains("se recogieron 1 de 2");
    }

    @Test
    void aListingWithNoReservationsExpiresWhenItsWindowEnds() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        windowEnded(listingId);

        expirationService.runOnce();

        assertThat(listingStatus(listingId)).isEqualTo("EXPIRED");
        assertThat(jdbcTemplate.queryForObject("SELECT message FROM notification WHERE listing_id = ? "
                + "AND type = 'LISTING_FINISHED'", String.class, listingId)).contains("se recogieron 0 de 5");
    }

    @Test
    void itLeavesEverythingElseUntouched() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        UUID stillOpen = createActiveListing(owner, farWindow());                         // ventana futura
        UUID reservationOpen = reserve(client, stillOpen, 1);
        UUID draft = createActiveListing(owner, farWindow("publishNow", false));          // borrador
        windowEnded(draft);
        UUID pickedUpListing = createActiveListing(owner, farWindow());
        UUID picked = reserve(client, pickedUpListing, 1);
        pickUp(owner, picked);
        UUID cancelledListing = createActiveListing(owner, farWindow());
        UUID cancelled = reserve(client, cancelledListing, 1);
        mockMvc.perform(post("/api/reservations/" + cancelled + "/cancel").header(HttpHeaders.AUTHORIZATION, client.bearer()))
                .andExpect(status().isOk());
        windowEnded(pickedUpListing);
        windowEnded(cancelledListing);

        expirationService.runOnce();

        assertThat(reservationStatus(reservationOpen)).isEqualTo("CONFIRMED");
        assertThat(listingStatus(stillOpen)).isEqualTo("ACTIVE");
        assertThat(listingStatus(draft)).isEqualTo("DRAFT");
        assertThat(reservationStatus(picked)).isEqualTo("PICKED_UP");   // una recogida NO cuenta como inasistencia
        assertThat(reservationStatus(cancelled)).isEqualTo("CANCELLED");
        assertThat(noShows(client)).isZero();
    }
}
