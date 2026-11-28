package com.rescatto.reservation;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * PRUEBAS DE CONCURRENCIA REALES: hilos simultáneos contra PostgreSQL real (Testcontainers).
 * Demuestran que dos personas nunca reservan más unidades de las que existen y que no hay interbloqueos.
 */
class ReservationConcurrencyTest extends ApiTestBase {

    private Map<String, Object> farWindow(Object... extra) {
        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("pickupStart", Instant.now().plus(Duration.ofHours(3)));
        overrides.put("pickupDeadline", Instant.now().plus(Duration.ofHours(6)));
        for (int index = 0; index < extra.length; index += 2) {
            overrides.put((String) extra[index], extra[index + 1]);
        }
        return overrides;
    }

    private int call(AuthTestClient.Session actor, String path, Object body) throws Exception {
        var request = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path).header(HttpHeaders.AUTHORIZATION, actor.bearer());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mockMvc.perform(request).andReturn().getResponse().getStatus();
    }

    private int reserve(AuthTestClient.Session client, UUID listingId, int quantity) throws Exception {
        return call(client, "/api/reservations", Map.of("listingId", listingId.toString(), "quantity", quantity));
    }

    private Map<String, Object> listingRow(UUID listingId) {
        return jdbcTemplate.queryForMap("SELECT available_quantity, total_quantity, status FROM food_listing WHERE id = ?",
                listingId);
    }

    private long heldUnits(UUID listingId) {
        return jdbcTemplate.queryForObject("SELECT coalesce(sum(quantity), 0) FROM reservation WHERE listing_id = ? "
                + "AND status IN ('CONFIRMED', 'PICKED_UP', 'EXPIRED')", Long.class, listingId);
    }

    private long count(String status, UUID listingId) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM reservation WHERE listing_id = ? AND status = ?",
                Long.class, listingId, status);
    }

    private List<AuthTestClient.Session> clients(int amount) throws Exception {
        List<AuthTestClient.Session> sessions = new ArrayList<>();
        for (int index = 0; index < amount; index++) {
            sessions.add(auth.registerClient());
        }
        return sessions;
    }

    /** La prueba exigida: 10 hilos reservando la última unidad. Solo 1 gana. */
    @Test
    void tenThreadsReservingTheLastUnitExactlyOneWins() throws Exception {
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow("quantity", 1));
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (AuthTestClient.Session client : clients(10)) {
            tasks.add(() -> reserve(client, listingId, 1));
        }

        List<Integer> statuses = runConcurrently(tasks);

        assertThat(statuses.stream().filter(code -> code == 201).count()).isEqualTo(1);
        assertThat(statuses.stream().filter(code -> code == 409).count()).isEqualTo(9);
        assertThat(statuses).doesNotContain(500);
        Map<String, Object> row = listingRow(listingId);
        assertThat(row.get("available_quantity")).isEqualTo(0);
        assertThat(row.get("status")).isEqualTo("SOLD_OUT");
        assertThat(count("CONFIRMED", listingId)).isEqualTo(1);
    }

    @Test
    void fiveUnitsAndTwentyBuyersExactlyFiveSucceedAndNothingIsOversold() throws Exception {
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow("quantity", 5));
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (AuthTestClient.Session client : clients(20)) {
            tasks.add(() -> reserve(client, listingId, 1));
        }

        List<Integer> statuses = runConcurrently(tasks);

        assertThat(statuses.stream().filter(code -> code == 201).count()).isEqualTo(5);
        assertThat(statuses.stream().filter(code -> code == 409).count()).isEqualTo(15);
        assertThat(statuses).doesNotContain(500);
        assertThat(heldUnits(listingId)).isEqualTo(5);
        assertThat(listingRow(listingId).get("available_quantity")).isEqualTo(0);
    }

    @Test
    void mixedQuantitiesNeverExceedTheStock() throws Exception {
        // 3 unidades y 6 compradores que piden 2: solo uno cabe (2); queda 1 sin vender.
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow("quantity", 3));
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (AuthTestClient.Session client : clients(6)) {
            tasks.add(() -> reserve(client, listingId, 2));
        }

        List<Integer> statuses = runConcurrently(tasks);

        assertThat(statuses.stream().filter(code -> code == 201).count()).isEqualTo(1);
        // Quien no cabe recibe un 409 limpio de la lógica (no un 500 de la restricción de la BD).
        assertThat(statuses.stream().filter(code -> code == 409).count()).isEqualTo(5);
        assertThat(statuses).doesNotContain(500);
        assertThat(heldUnits(listingId)).isEqualTo(2);
        assertThat(listingRow(listingId).get("available_quantity")).isEqualTo(1);
        assertThat(listingRow(listingId).get("status")).isEqualTo("ACTIVE");
        assertThat(reserve(auth.registerClient(), listingId, 1)).isEqualTo(201); // la unidad restante sigue vendible
    }

    @Test
    void theActiveReservationLimitHoldsWhenTheSameClientFiresManyAtOnce() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        List<UUID> listings = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            listings.add(createActiveListing(owner, farWindow()));
        }
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (UUID listingId : listings) {
            tasks.add(() -> reserve(client, listingId, 1));
        }

        List<Integer> statuses = runConcurrently(tasks);

        assertThat(statuses.stream().filter(code -> code == 201).count()).isEqualTo(3); // máximo 3 activas
        assertThat(statuses.stream().filter(code -> code == 409).count()).isEqualTo(5);
        assertThat(statuses).doesNotContain(500);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM reservation WHERE client_id = ?", Long.class,
                client.userId())).isEqualTo(3);
        // Los intentos rechazados no dejaron unidades descontadas.
        long totalHeld = listings.stream().mapToLong(this::heldUnits).sum();
        assertThat(totalHeld).isEqualTo(3);
    }

    @Test
    void reservingWhileAnotherClientCancelsKeepsTheInventoryConsistent() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        for (int round = 0; round < 15; round++) {
            UUID listingId = createActiveListing(owner, farWindow("quantity", 1));
            AuthTestClient.Session holder = auth.registerClient();
            AuthTestClient.Session competitor = auth.registerClient();
            reserve(holder, listingId, 1);
            UUID heldReservation = jdbcTemplate.queryForObject("SELECT id FROM reservation WHERE listing_id = ?",
                    UUID.class, listingId);

            List<Integer> statuses = runConcurrently(List.of(
                    () -> call(holder, "/api/reservations/" + heldReservation + "/cancel", null),
                    () -> reserve(competitor, listingId, 1)));

            assertThat(statuses).doesNotContain(500);
            // Invariante: unidades disponibles + unidades en reservas vivas = total, siempre.
            assertThat((Integer) listingRow(listingId).get("available_quantity") + heldUnits(listingId)).isEqualTo(1);
            assertThat(count("CONFIRMED", listingId)).isLessThanOrEqualTo(1);
        }
    }

    @Test
    void cancelAndPickupOnTheSameReservationExactlyOneWins() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        for (int round = 0; round < 10; round++) {
            UUID listingId = createActiveListing(owner, farWindow("quantity", 2));
            AuthTestClient.Session client = auth.registerClient();
            reserve(client, listingId, 1);
            UUID reservationId = jdbcTemplate.queryForObject("SELECT id FROM reservation WHERE listing_id = ?",
                    UUID.class, listingId);
            String code = jdbcTemplate.queryForObject("SELECT pickup_code FROM reservation WHERE id = ?", String.class,
                    reservationId);

            List<Integer> statuses = runConcurrently(List.of(
                    () -> call(client, "/api/reservations/" + reservationId + "/cancel", null),
                    () -> call(owner, "/api/businesses/me/reservations/" + reservationId + "/pickup", Map.of("code", code))));

            assertThat(statuses).containsExactlyInAnyOrder(200, 409);
            String finalStatus = jdbcTemplate.queryForObject("SELECT status FROM reservation WHERE id = ?",
                    String.class, reservationId);
            assertThat(finalStatus).isIn("CANCELLED", "PICKED_UP");
            // Si ganó la cancelación, la unidad volvió; si ganó la recogida, sigue reservada.
            assertThat(listingRow(listingId).get("available_quantity")).isEqualTo(finalStatus.equals("CANCELLED") ? 2 : 1);
        }
    }

    /** Cancelar la publicación, recoger y reservar a la vez: nadie debe recibir un 500 por interbloqueo. */
    @Test
    void cancellingTheListingWhileReservingAndPickingUpCausesNoDeadlocks() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        for (int round = 0; round < 15; round++) {
            UUID listingId = createActiveListing(owner, farWindow("quantity", 5));
            AuthTestClient.Session holder = auth.registerClient();
            reserve(holder, listingId, 1);
            UUID reservationId = jdbcTemplate.queryForObject("SELECT id FROM reservation WHERE listing_id = ?",
                    UUID.class, listingId);
            String code = jdbcTemplate.queryForObject("SELECT pickup_code FROM reservation WHERE id = ?", String.class,
                    reservationId);
            AuthTestClient.Session newcomer = auth.registerClient();

            List<Integer> statuses = runConcurrently(List.of(
                    () -> call(owner, "/api/businesses/me/listings/" + listingId + "/cancel", null),
                    () -> call(owner, "/api/businesses/me/reservations/" + reservationId + "/pickup", Map.of("code", code)),
                    () -> reserve(newcomer, listingId, 1),
                    () -> call(holder, "/api/reservations/" + reservationId + "/cancel", null)));

            assertThat(statuses).as("ronda %d: %s", round, statuses).doesNotContain(500);
            assertThat(jdbcTemplate.queryForObject("SELECT status FROM food_listing WHERE id = ?", String.class, listingId))
                    .isEqualTo("CANCELLED");
            // Sin reservas "vivas" huérfanas dentro de una publicación cancelada.
            assertThat(count("CONFIRMED", listingId)).isZero();
        }
    }
}
