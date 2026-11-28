package com.rescatto.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class ReservationApiTest extends ApiTestBase {

    private static final String RESERVATIONS = "/api/reservations";
    private static final String BUSINESS_RESERVATIONS = "/api/businesses/me/reservations";

    /** Publicación cuya recogida empieza en 3 h: la cancelación (hasta 60 min antes del inicio) sigue permitida. */
    private Map<String, Object> farWindow(Object... extra) {
        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("pickupStart", Instant.now().plus(Duration.ofHours(3)));
        overrides.put("pickupDeadline", Instant.now().plus(Duration.ofHours(6)));
        for (int index = 0; index < extra.length; index += 2) {
            overrides.put((String) extra[index], extra[index + 1]);
        }
        return overrides;
    }

    private ResultActions send(MockHttpServletRequestBuilder request, AuthTestClient.Session actor, Object body)
            throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, actor.bearer());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mockMvc.perform(request);
    }

    private ResultActions reserve(AuthTestClient.Session client, UUID listingId, Object quantity) throws Exception {
        return send(post(RESERVATIONS), client, Map.of("listingId", listingId.toString(), "quantity", quantity));
    }

    private UUID reserveOk(AuthTestClient.Session client, UUID listingId, int quantity) throws Exception {
        String body = reserve(client, listingId, quantity).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(body).get("id").asText());
    }

    private int available(UUID listingId) {
        return jdbcTemplate.queryForObject("SELECT available_quantity FROM food_listing WHERE id = ?",
                Integer.class, listingId);
    }

    private String listingStatus(UUID listingId) {
        return jdbcTemplate.queryForObject("SELECT status FROM food_listing WHERE id = ?", String.class, listingId);
    }

    private String reservationStatus(UUID reservationId) {
        return jdbcTemplate.queryForObject("SELECT status FROM reservation WHERE id = ?", String.class, reservationId);
    }

    private String codeOf(UUID reservationId) {
        return jdbcTemplate.queryForObject("SELECT pickup_code FROM reservation WHERE id = ?", String.class, reservationId);
    }

    private int notificationsOf(UUID userId, String type) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM notification WHERE user_id = ? AND type = ?",
                Integer.class, userId, type);
    }

    // ---------- Reservar ----------

    @Test
    void reservingConfirmsImmediatelyDecrementsStockAndReturnsTheCode() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        AuthTestClient.Session client = auth.registerClient();

        reserve(client, listingId, 3).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.unitPrice").value(5000))
                .andExpect(jsonPath("$.totalPrice").value(15000))
                .andExpect(jsonPath("$.pickupCode").value(matchesPattern("[A-HJ-KM-NP-Z2-9]{6}")))
                .andExpect(jsonPath("$.cancellableUntil").isNotEmpty())
                .andExpect(jsonPath("$.listing.business.name").exists());

        assertThat(available(listingId)).isEqualTo(2);
        assertThat(listingStatus(listingId)).isEqualTo("ACTIVE");
        assertThat(notificationsOf(client.userId(), "RESERVATION_CONFIRMED")).isEqualTo(1);
        assertThat(notificationsOf(owner.userId(), "RESERVATION_RECEIVED")).isEqualTo(1);
    }

    @Test
    void theClientCannotChoosePriceStatusOrCode() throws Exception {
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow());
        AuthTestClient.Session client = auth.registerClient();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("listingId", listingId.toString());
        body.put("quantity", 2);
        body.put("unitPrice", 1);
        body.put("totalPrice", 1);
        body.put("status", "PICKED_UP");
        body.put("pickupCode", "AAAAAA");
        body.put("clientId", UUID.randomUUID().toString());

        send(post(RESERVATIONS), client, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.unitPrice").value(5000))
                .andExpect(jsonPath("$.totalPrice").value(10000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.pickupCode").value(org.hamcrest.Matchers.not("AAAAAA")));
        assertThat(jdbcTemplate.queryForObject("SELECT client_id FROM reservation WHERE listing_id = ?",
                UUID.class, listingId)).isEqualTo(client.userId()); // el cliente sale del token
    }

    @Test
    void takingTheLastUnitMarksTheListingSoldOutAndBlocksNewReservations() throws Exception {
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow("quantity", 2));

        reserveOk(auth.registerClient(), listingId, 2);

        assertThat(listingStatus(listingId)).isEqualTo("SOLD_OUT");
        assertThat(available(listingId)).isZero();
        reserve(auth.registerClient(), listingId, 1).andExpect(status().isConflict());
    }

    @Test
    void cannotReserveMoreThanAvailableOrAnInvalidQuantity() throws Exception {
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow("quantity", 4));
        AuthTestClient.Session client = auth.registerClient();

        reserve(client, listingId, 5).andExpect(status().isConflict()); // 5 permitido por reserva, pero solo hay 4
        reserve(client, listingId, 6).andExpect(status().isBadRequest()); // supera el máximo por reserva (5)
        reserve(client, listingId, 0).andExpect(status().isBadRequest());
        reserve(client, listingId, -1).andExpect(status().isBadRequest());
        reserve(client, listingId, 51).andExpect(status().isBadRequest());
        send(post(RESERVATIONS), client, Map.of("quantity", 1)).andExpect(status().isBadRequest());
        assertThat(available(listingId)).isEqualTo(4); // ningún intento fallido descontó nada
    }

    @Test
    void unavailableListingsCannotBeReserved() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();

        UUID draft = createActiveListing(owner, farWindow("publishNow", false));
        UUID cancelled = createActiveListing(owner, farWindow());
        jdbcTemplate.update("UPDATE food_listing SET status = 'CANCELLED' WHERE id = ?", cancelled);
        UUID expired = createActiveListing(owner, farWindow());
        jdbcTemplate.update("UPDATE food_listing SET pickup_start = now() - interval '5 hours', "
                + "pickup_deadline = now() - interval '1 hour' WHERE id = ?", expired);
        UUID ofSuspended = createActiveListing(verifiedBusinessOwner(), farWindow());
        jdbcTemplate.update("UPDATE business SET verification_status = 'SUSPENDED', status_reason = 'x' WHERE id = "
                + "(SELECT business_id FROM food_listing WHERE id = ?)", ofSuspended);

        for (UUID unavailable : List.of(draft, cancelled, expired, ofSuspended)) {
            reserve(client, unavailable, 1).andExpect(status().isConflict());
        }
        reserve(client, UUID.randomUUID(), 1).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM reservation WHERE client_id = ?",
                Integer.class, client.userId())).isZero();
    }

    @Test
    void onlyClientsCanReserve() throws Exception {
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow());

        reserve(verifiedBusinessOwner(), listingId, 1).andExpect(status().isForbidden());
        reserve(auth.createAdmin(), listingId, 1).andExpect(status().isForbidden());
        mockMvc.perform(post(RESERVATIONS).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("listingId", listingId.toString(), "quantity", 1)))).andExpect(status().isUnauthorized());
        assertThat(available(listingId)).isEqualTo(5);
    }

    @Test
    void organizationsOnlyReserveFreeListingsAndAFailedAttemptLeavesStockIntact() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID paid = createActiveListing(owner, farWindow());
        UUID free = createActiveListing(owner, farWindow("free", true, "rescuePrice", 0, "originalPrice", null));
        AuthTestClient.Session organization = auth.registerOrganization();

        reserve(organization, paid, 1).andExpect(status().isForbidden());
        assertThat(available(paid)).isEqualTo(5); // el descuento se revirtió junto con la transacción

        reserve(organization, free, 2).andExpect(status().isCreated()).andExpect(jsonPath("$.totalPrice").value(0));
        assertThat(available(free)).isEqualTo(3);
    }

    @Test
    void suspendedAndRestrictedClientsCannotReserve() throws Exception {
        UUID listingId = createActiveListing(verifiedBusinessOwner(), farWindow());
        AuthTestClient.Session suspended = auth.registerClient();
        AuthTestClient.Session restricted = auth.registerClient();
        jdbcTemplate.update("UPDATE app_user SET status = 'SUSPENDED' WHERE id = ?", suspended.userId());
        jdbcTemplate.update("UPDATE app_user SET restricted_until = now() + interval '3 days' WHERE id = ?",
                restricted.userId());

        reserve(suspended, listingId, 1).andExpect(status().isForbidden()); // el token vive 15 min: se revalida en BD
        reserve(restricted, listingId, 1).andExpect(status().isForbidden());
        assertThat(available(listingId)).isEqualTo(5);
    }

    @Test
    void aClientHasAtMostThreeActiveReservationsAndFinishedOnesDoNotCount() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        List<UUID> reservations = new java.util.ArrayList<>();
        for (int index = 0; index < 3; index++) {
            reservations.add(reserveOk(client, createActiveListing(owner, farWindow()), 1));
        }
        UUID fourth = createActiveListing(owner, farWindow());

        reserve(client, fourth, 1).andExpect(status().isConflict());
        assertThat(available(fourth)).isEqualTo(5);

        send(post(RESERVATIONS + "/" + reservations.get(0) + "/cancel"), client, null).andExpect(status().isOk());
        reserve(client, fourth, 1).andExpect(status().isCreated());   // al cancelar una se libera un cupo

        jdbcTemplate.update("UPDATE reservation SET status = 'PICKED_UP', picked_up_at = now() WHERE id = ?",
                reservations.get(1));
        reserve(client, createActiveListing(owner, farWindow()), 1).andExpect(status().isCreated()); // recogida no cuenta
    }

    @Test
    void theReservationKeepsThePriceItWasMadeAtEvenIfTheBusinessEditsIt() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        Map<String, Object> window = farWindow();
        UUID listingId = createActiveListing(owner, window);
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, listingId, 2);

        Map<String, Object> edit = new LinkedHashMap<>();
        edit.put("name", "Combo de panes del día");
        edit.put("categoryId", 1);
        edit.put("rescuePrice", 9000);
        edit.put("originalPrice", 12000);
        edit.put("free", false);
        edit.put("quantity", 5);
        edit.put("pickupStart", window.get("pickupStart"));
        edit.put("pickupDeadline", window.get("pickupDeadline"));
        send(put("/api/businesses/me/listings/" + listingId), owner, edit).andExpect(status().isOk());

        send(get(RESERVATIONS + "/" + reservationId), client, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.unitPrice").value(5000)).andExpect(jsonPath("$.totalPrice").value(10000));
    }

    // ---------- Mis reservas ----------

    @Test
    void myReservationsSplitIntoActiveAndHistoryAndAreIsolatedPerClient() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        AuthTestClient.Session other = auth.registerClient();
        UUID active = reserveOk(client, createActiveListing(owner, farWindow()), 1);
        UUID toCancel = reserveOk(client, createActiveListing(owner, farWindow()), 1);
        send(post(RESERVATIONS + "/" + toCancel + "/cancel"), client, null).andExpect(status().isOk());
        reserveOk(other, createActiveListing(owner, farWindow()), 1);

        send(get(RESERVATIONS), client, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.content[0].id").value(active.toString()));
        send(get(RESERVATIONS + "?history=true"), client, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.content[0].id").value(toCancel.toString()))
                .andExpect(jsonPath("$.content[0].status").value("CANCELLED"));

        send(get(RESERVATIONS + "/" + active), other, null).andExpect(status().isNotFound());   // ajena
        send(get(RESERVATIONS + "/" + UUID.randomUUID()), client, null).andExpect(status().isNotFound());
    }

    // ---------- Cancelar ----------

    @Test
    void cancellingReturnsTheUnitsAndAReopenedListingIsActiveAgain() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow("quantity", 2));
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, listingId, 2);
        assertThat(listingStatus(listingId)).isEqualTo("SOLD_OUT");

        send(post(RESERVATIONS + "/" + reservationId + "/cancel"), client, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED")).andExpect(jsonPath("$.cancellableUntil").doesNotExist());

        assertThat(available(listingId)).isEqualTo(2);
        assertThat(listingStatus(listingId)).isEqualTo("ACTIVE");
        assertThat(notificationsOf(owner.userId(), "RESERVATION_CANCELLED")).isEqualTo(1);
        reserve(auth.registerClient(), listingId, 2).andExpect(status().isCreated()); // otro cliente la toma
    }

    @Test
    void cancellingTooCloseToTheStartIsRejectedAndKeepsTheReservation() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        // Empieza en 30 min: ya pasó el límite de 60 min antes del inicio.
        UUID listingId = createActiveListing(owner, farWindow("pickupStart", Instant.now().plus(Duration.ofMinutes(30)),
                "pickupDeadline", Instant.now().plus(Duration.ofHours(3))));
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, listingId, 1);

        send(post(RESERVATIONS + "/" + reservationId + "/cancel"), client, null).andExpect(status().isConflict());
        assertThat(reservationStatus(reservationId)).isEqualTo("CONFIRMED");
        assertThat(available(listingId)).isEqualTo(4);
    }

    @Test
    void cancellingIsOnlyForTheOwnerAndOnlyOnce() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, createActiveListing(owner, farWindow()), 1);

        send(post(RESERVATIONS + "/" + reservationId + "/cancel"), auth.registerClient(), null).andExpect(status().isNotFound());
        assertThat(reservationStatus(reservationId)).isEqualTo("CONFIRMED");

        send(post(RESERVATIONS + "/" + reservationId + "/cancel"), client, null).andExpect(status().isOk());
        send(post(RESERVATIONS + "/" + reservationId + "/cancel"), client, null).andExpect(status().isConflict());
    }

    @Test
    void aPickedUpReservationCannotBeCancelled() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, createActiveListing(owner, farWindow()), 1);
        send(post(BUSINESS_RESERVATIONS + "/" + reservationId + "/pickup"), owner, Map.of("code", codeOf(reservationId)))
                .andExpect(status().isOk());

        send(post(RESERVATIONS + "/" + reservationId + "/cancel"), client, null).andExpect(status().isConflict());
    }

    // ---------- Vista del negocio ----------

    @Test
    void theBusinessSeesOnlyItsReservationsWithoutTheCodeNorTheClientsEmail() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session otherBusiness = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        UUID mine = reserveOk(client, createActiveListing(owner, farWindow()), 2);
        reserveOk(client, createActiveListing(otherBusiness, farWindow()), 1);

        String body = send(get(BUSINESS_RESERVATIONS), owner, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.content[0].id").value(mine.toString()))
                .andExpect(jsonPath("$.content[0].client.name").value("Persona de Prueba"))
                .andExpect(jsonPath("$.content[0].codeAttemptsRemaining").value(5))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("pickupCode").doesNotContain(codeOf(mine)).doesNotContain(client.email());

        send(get(BUSINESS_RESERVATIONS), client, null).andExpect(status().isForbidden());
    }

    // ---------- Confirmar la recogida ----------

    @Test
    void theBusinessConfirmsPickupWithTheCodeIgnoringCaseAndSpaces() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, createActiveListing(owner, farWindow()), 1);
        String code = codeOf(reservationId);
        String typed = " " + code.substring(0, 3).toLowerCase() + "-" + code.substring(3) + " ";

        send(post(BUSINESS_RESERVATIONS + "/" + reservationId + "/pickup"), owner, Map.of("code", typed))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PICKED_UP"))
                .andExpect(jsonPath("$.pickedUpAt").isNotEmpty());

        assertThat(notificationsOf(client.userId(), "PICKUP_COMPLETED")).isEqualTo(1);
        send(post(BUSINESS_RESERVATIONS + "/" + reservationId + "/pickup"), owner, Map.of("code", code))
                .andExpect(status().isConflict()); // ya recogida
    }

    @Test
    void wrongCodesAreCountedAndAfterFiveTheReservationIsBlockedEvenWithTheRightCode() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID reservationId = reserveOk(auth.registerClient(), createActiveListing(owner, farWindow()), 1);
        String path = BUSINESS_RESERVATIONS + "/" + reservationId + "/pickup";

        send(post(path), owner, Map.of("code", "ZZZZZZ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Te quedan 4 intentos")));
        assertThat(jdbcTemplate.queryForObject("SELECT code_attempts FROM reservation WHERE id = ?", Integer.class,
                reservationId)).isEqualTo(1); // el intento fallido SÍ quedó guardado (noRollbackFor)

        for (int attempt = 2; attempt <= 5; attempt++) {
            send(post(path), owner, Map.of("code", "ZZZZZZ")).andExpect(status().isBadRequest());
        }
        send(post(path), owner, Map.of("code", codeOf(reservationId))).andExpect(status().isConflict()); // bloqueada
        assertThat(reservationStatus(reservationId)).isEqualTo("CONFIRMED");
    }

    @Test
    void onlyTheBusinessThatOwnsTheListingCanConfirmThePickup() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID reservationId = reserveOk(auth.registerClient(), createActiveListing(owner, farWindow()), 1);
        String path = BUSINESS_RESERVATIONS + "/" + reservationId + "/pickup";
        Map<String, String> correctCode = Map.of("code", codeOf(reservationId));

        send(post(path), verifiedBusinessOwner(), correctCode).andExpect(status().isNotFound()); // otro negocio
        send(post(path), auth.registerClient(), correctCode).andExpect(status().isForbidden());
        mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json(correctCode)))
                .andExpect(status().isUnauthorized());
        send(post(BUSINESS_RESERVATIONS + "/" + UUID.randomUUID() + "/pickup"), owner, correctCode)
                .andExpect(status().isNotFound());
        assertThat(reservationStatus(reservationId)).isEqualTo("CONFIRMED");
        send(post(path), owner, Map.of("code", " ")).andExpect(status().isBadRequest());
    }

    @Test
    void aCancelledReservationCannotBePickedUp() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, createActiveListing(owner, farWindow()), 1);
        String code = codeOf(reservationId);
        send(post(RESERVATIONS + "/" + reservationId + "/cancel"), client, null).andExpect(status().isOk());

        send(post(BUSINESS_RESERVATIONS + "/" + reservationId + "/pickup"), owner, Map.of("code", code))
                .andExpect(status().isConflict());
    }

    @Test
    void pickingUpTheLastPendingReservationOfASoldOutListingCompletesIt() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow("quantity", 2));
        UUID first = reserveOk(auth.registerClient(), listingId, 1);
        UUID second = reserveOk(auth.registerClient(), listingId, 1);
        assertThat(listingStatus(listingId)).isEqualTo("SOLD_OUT");

        send(post(BUSINESS_RESERVATIONS + "/" + first + "/pickup"), owner, Map.of("code", codeOf(first)))
                .andExpect(status().isOk());
        assertThat(listingStatus(listingId)).isEqualTo("SOLD_OUT"); // aún falta una por recoger

        send(post(BUSINESS_RESERVATIONS + "/" + second + "/pickup"), owner, Map.of("code", codeOf(second)))
                .andExpect(status().isOk());
        assertThat(listingStatus(listingId)).isEqualTo("COMPLETED");
    }

    // ---------- Cancelación de la publicación ----------

    @Test
    void cancellingAListingCancelsItsReservationsAndNotifiesEachClient() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        AuthTestClient.Session clientA = auth.registerClient();
        AuthTestClient.Session clientB = auth.registerClient();
        UUID reservationA = reserveOk(clientA, listingId, 1);
        UUID reservationB = reserveOk(clientB, listingId, 2);

        send(post("/api/businesses/me/listings/" + listingId + "/cancel"), owner, Map.of("reason", "Se dañó el horno"))
                .andExpect(status().isOk());

        assertThat(reservationStatus(reservationA)).isEqualTo("CANCELLED");
        assertThat(reservationStatus(reservationB)).isEqualTo("CANCELLED");
        assertThat(notificationsOf(clientA.userId(), "LISTING_CANCELLED")).isEqualTo(1);
        assertThat(notificationsOf(clientB.userId(), "LISTING_CANCELLED")).isEqualTo(1);
        // Que el negocio cancele NO cuenta como inasistencia del cliente.
        assertThat(jdbcTemplate.queryForObject("SELECT no_show_count FROM app_user WHERE id = ?", Integer.class,
                clientA.userId())).isZero();
    }

    @Test
    void anAdminModerationCancellationAlsoCancelsTheReservations() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        AuthTestClient.Session client = auth.registerClient();
        UUID reservationId = reserveOk(client, listingId, 1);

        send(post("/api/admin/listings/" + listingId + "/cancel"), auth.createAdmin(), Map.of("reason", "Contenido inapropiado"))
                .andExpect(status().isOk());

        assertThat(reservationStatus(reservationId)).isEqualTo("CANCELLED");
        JsonNode notice = objectMapper.readTree(send(get("/api/notifications"), client, null)
                .andReturn().getResponse().getContentAsString()).get("content").get(0);
        assertThat(notice.get("message").asText()).contains("RESCATTO");
    }

    // ---------- Base de datos como red de seguridad ----------

    @Test
    void databaseRejectsInconsistentReservationsEvenIfTheAppFails() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActiveListing(owner, farWindow());
        UUID reservationId = reserveOk(auth.registerClient(), listingId, 2);

        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("UPDATE reservation SET total_price = 1 WHERE id = ?", reservationId));
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("UPDATE reservation SET status = 'PICKED_UP' WHERE id = ?", reservationId));
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("UPDATE reservation SET status = 'INVENTADO' WHERE id = ?", reservationId));
    }
}
