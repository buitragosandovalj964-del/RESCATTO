package com.rescatto.listing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.ResultActions;

@RecordApplicationEvents
class ListingApiTest extends ApiTestBase {

    private static final String BASE = "/api/businesses/me/listings";

    @Autowired
    private ApplicationEvents events;

    private Map<String, Object> listingBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Combo de panes del día");
        body.put("description", "Panes variados del día");
        body.put("categoryId", 1);
        body.put("originalPrice", 12000);
        body.put("rescuePrice", 5000);
        body.put("free", false);
        body.put("quantity", 5);
        body.put("pickupStart", Instant.now().plus(Duration.ofHours(1)));
        body.put("pickupDeadline", Instant.now().plus(Duration.ofHours(4)));
        body.put("pickupConditions", "Presentar el código en caja");
        body.put("allergens", "Contiene gluten y huevo (informado por el negocio)");
        return body;
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            AuthTestClient.Session actor, Object body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, actor.bearer());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mockMvc.perform(request);
    }

    private UUID create(AuthTestClient.Session owner, Map<String, Object> body) throws Exception {
        String response = send(post(BASE), owner, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(response).get("id").asText());
    }

    private UUID createActive(AuthTestClient.Session owner) throws Exception {
        Map<String, Object> body = listingBody();
        body.put("publishNow", true);
        return create(owner, body);
    }

    private String statusOf(UUID listingId) {
        return jdbcTemplate.queryForObject("SELECT status FROM food_listing WHERE id = ?", String.class, listingId);
    }

    private void simulateReserved(UUID listingId, int units) {
        jdbcTemplate.update("UPDATE food_listing SET available_quantity = available_quantity - ? WHERE id = ?",
                units, listingId);
    }

    // ---------- Crear y publicar ----------

    @Test
    void verifiedBusinessCreatesADraftThatIsNotYetReservable() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();

        send(post(BASE), owner, listingBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.totalQuantity").value(5))
                .andExpect(jsonPath("$.availableQuantity").value(5))
                .andExpect(jsonPath("$.reservedQuantity").value(0))
                .andExpect(jsonPath("$.categoryName").value("Panadería"))
                .andExpect(jsonPath("$.allergens").value("Contiene gluten y huevo (informado por el negocio)"));
    }

    @Test
    void publishNowCreatesAnActiveListing() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        Map<String, Object> body = listingBody();
        body.put("publishNow", true);

        send(post(BASE), owner, body).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void freeListingIsStoredWithZeroPrice() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        Map<String, Object> body = listingBody();
        body.put("free", true);
        body.remove("rescuePrice");

        send(post(BASE), owner, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.free").value(true))
                .andExpect(jsonPath("$.rescuePrice").value(0));
    }

    @Test
    void clientAndStateAreDecidedByTheBackendNotTheRequest() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        Map<String, Object> body = listingBody();
        body.put("status", "ACTIVE");
        body.put("availableQuantity", 999);
        body.put("businessId", UUID.randomUUID().toString());

        send(post(BASE), owner, body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.availableQuantity").value(5));
    }

    @Test
    void onlyVerifiedBusinessesCanPublish() throws Exception {
        AuthTestClient.Session pendingOwner = auth.registerBusiness();
        send(post(BASE), pendingOwner, listingBody()).andExpect(status().isNotFound()); // aún sin negocio

        Map<String, Object> business = Map.of("name", "Pendiente", "businessType", "CAFE", "address", "Calle 1",
                "city", "Bucaramanga", "latitude", 7.12, "longitude", -73.12);
        send(post("/api/businesses/me"), pendingOwner, business).andExpect(status().isCreated());
        send(post(BASE), pendingOwner, listingBody()).andExpect(status().isForbidden()); // PENDING
    }

    @Test
    void suspendedBusinessCannotCreateEditOrPublishButCanStillCancel() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActive(owner);
        jdbcTemplate.update("UPDATE business SET verification_status = 'SUSPENDED', status_reason = 'x' "
                + "WHERE owner_id = ?", owner.userId());

        send(post(BASE), owner, listingBody()).andExpect(status().isForbidden());
        send(put(BASE + "/" + listingId), owner, listingBody()).andExpect(status().isForbidden());
        send(post(BASE + "/" + listingId + "/cancel"), owner, null).andExpect(status().isOk());
    }

    @Test
    void onlyBusinessRoleCanManageListings() throws Exception {
        send(post(BASE), auth.registerClient(), listingBody()).andExpect(status().isForbidden());
        send(post(BASE), auth.createAdmin(), listingBody()).andExpect(status().isForbidden());
        mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());
    }

    @Test
    void validatesPricesWindowCategoryAndQuantity() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();

        Map<String, Object> freeWithPrice = listingBody();
        freeWithPrice.put("free", true);
        send(post(BASE), owner, freeWithPrice).andExpect(status().isBadRequest());

        Map<String, Object> noPrice = listingBody();
        noPrice.remove("rescuePrice");
        send(post(BASE), owner, noPrice).andExpect(status().isBadRequest());

        Map<String, Object> originalBelowRescue = listingBody();
        originalBelowRescue.put("originalPrice", 3000);
        send(post(BASE), owner, originalBelowRescue).andExpect(status().isBadRequest());

        Map<String, Object> deadlineInPast = listingBody();
        deadlineInPast.put("pickupStart", Instant.now().minus(Duration.ofHours(5)));
        deadlineInPast.put("pickupDeadline", Instant.now().minus(Duration.ofHours(1)));
        send(post(BASE), owner, deadlineInPast).andExpect(status().isBadRequest());

        Map<String, Object> tooFar = listingBody();
        tooFar.put("pickupStart", Instant.now().plus(Duration.ofDays(9)));
        tooFar.put("pickupDeadline", Instant.now().plus(Duration.ofDays(9)).plus(Duration.ofHours(2)));
        send(post(BASE), owner, tooFar).andExpect(status().isBadRequest());

        Map<String, Object> badCategory = listingBody();
        badCategory.put("categoryId", 99);
        send(post(BASE), owner, badCategory).andExpect(status().isBadRequest());

        Map<String, Object> zeroQuantity = listingBody();
        zeroQuantity.put("quantity", 0);
        send(post(BASE), owner, zeroQuantity).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists());

        Map<String, Object> badImage = listingBody();
        badImage.put("imageUrl", "javascript:alert(1)");
        send(post(BASE), owner, badImage).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.imageUrl").exists());
    }

    @Test
    void publishMovesDraftToActiveButOnlyOnce() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = create(owner, listingBody());

        send(post(BASE + "/" + listingId + "/publish"), owner, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        send(post(BASE + "/" + listingId + "/publish"), owner, null).andExpect(status().isConflict());
    }

    @Test
    void cannotPublishADraftWhoseDeadlineIsAlmostOver() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = create(owner, listingBody());
        jdbcTemplate.update("UPDATE food_listing SET pickup_start = now() - interval '2 hours', "
                + "pickup_deadline = now() + interval '5 minutes' WHERE id = ?", listingId);

        send(post(BASE + "/" + listingId + "/publish"), owner, null).andExpect(status().isConflict());
        assertThat(statusOf(listingId)).isEqualTo("DRAFT");
    }

    @Test
    void twoSimultaneousPublishesOnlyOneWins() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = create(owner, listingBody());

        CountDownLatch startTogether = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = List.of(
                    pool.submit(() -> {
                        startTogether.await();
                        return send(post(BASE + "/" + listingId + "/publish"), owner, null)
                                .andReturn().getResponse().getStatus();
                    }),
                    pool.submit(() -> {
                        startTogether.await();
                        return send(post(BASE + "/" + listingId + "/publish"), owner, null)
                                .andReturn().getResponse().getStatus();
                    }));
            startTogether.countDown();
            assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void hoursAreStoredAtSecondPrecisionSoEchoingThemBackIsNeverTreatedAsAChange() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        // Fracciones que PostgreSQL redondea hacia ARRIBA (cruzando incluso el milisegundo): el caso que fallaba.
        Instant base = Instant.now().plus(Duration.ofHours(1)).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        for (int nanos : new int[] {999_999_999, 999_999_500, 123_456_789, 500_000_500}) {
            Map<String, Object> body = listingBody();
            body.put("publishNow", true);
            body.put("pickupStart", base.plusNanos(nanos));
            body.put("pickupDeadline", base.plus(Duration.ofHours(3)).plusNanos(nanos));
            UUID listingId = create(owner, body);

            // Lo guardado no tiene fracción de segundo.
            Instant stored = jdbcTemplate.queryForObject(
                    "SELECT pickup_deadline FROM food_listing WHERE id = ?", java.sql.Timestamp.class, listingId)
                    .toInstant();
            assertThat(stored.getNano()).isZero();

            simulateReserved(listingId, 1);
            // Reenviar los mismos horarios (con su fracción) con unidades reservadas debe aceptarse.
            send(put(BASE + "/" + listingId), owner, body).andExpect(status().isOk());
        }
    }

    // ---------- Pausar ----------

    @Test
    void pauseReturnsAnActiveListingWithoutReservationsToDraft() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActive(owner);

        send(post(BASE + "/" + listingId + "/pause"), owner, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DRAFT"));
        send(post(BASE + "/" + listingId + "/pause"), owner, null).andExpect(status().isConflict()); // ya es DRAFT
    }

    @Test
    void cannotPauseAListingThatHasReservedUnits() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActive(owner);
        simulateReserved(listingId, 2);

        send(post(BASE + "/" + listingId + "/pause"), owner, null).andExpect(status().isConflict());
        assertThat(statusOf(listingId)).isEqualTo("ACTIVE");
    }

    // ---------- Editar ----------

    @Test
    void ownerEditsADraftFreely() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = create(owner, listingBody());
        Map<String, Object> edited = listingBody();
        edited.put("name", "Nombre editado");
        edited.put("quantity", 9);
        edited.put("status", "COMPLETED"); // intento de forzar el estado

        send(put(BASE + "/" + listingId), owner, edited).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nombre editado"))
                .andExpect(jsonPath("$.totalQuantity").value(9))
                .andExpect(jsonPath("$.availableQuantity").value(9))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void quantityCannotDropBelowTheReservedUnitsAndAvailabilityIsRecalculated() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        Map<String, Object> original = listingBody();
        original.put("publishNow", true);
        UUID listingId = create(owner, original); // 5 unidades
        simulateReserved(listingId, 3);            // 3 reservadas, 2 disponibles

        Map<String, Object> tooFew = new LinkedHashMap<>(original);
        tooFew.put("quantity", 2);
        send(put(BASE + "/" + listingId), owner, tooFew).andExpect(status().isConflict());

        Map<String, Object> more = new LinkedHashMap<>(original);
        more.put("quantity", 10);
        send(put(BASE + "/" + listingId), owner, more).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalQuantity").value(10))
                .andExpect(jsonPath("$.reservedQuantity").value(3))
                .andExpect(jsonPath("$.availableQuantity").value(7));
    }

    @Test
    void withReservationsCannotSwitchFreePaidMoveStartOrShortenTheDeadline() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        Map<String, Object> original = listingBody();
        original.put("publishNow", true);
        UUID listingId = create(owner, original);
        simulateReserved(listingId, 1);

        Map<String, Object> toFree = new LinkedHashMap<>(original);
        toFree.put("free", true);
        toFree.remove("rescuePrice");
        send(put(BASE + "/" + listingId), owner, toFree).andExpect(status().isConflict());

        Map<String, Object> movedStart = new LinkedHashMap<>(original);
        movedStart.put("pickupStart", Instant.now().plus(Duration.ofHours(2)));
        send(put(BASE + "/" + listingId), owner, movedStart).andExpect(status().isConflict());

        Map<String, Object> shorter = new LinkedHashMap<>(original);
        shorter.put("pickupDeadline", Instant.now().plus(Duration.ofHours(2)).plus(Duration.ofMinutes(30)));
        send(put(BASE + "/" + listingId), owner, shorter).andExpect(status().isConflict());

        Map<String, Object> extended = new LinkedHashMap<>(original);
        extended.put("pickupDeadline", ((Instant) original.get("pickupDeadline")).plus(Duration.ofHours(1)));
        extended.put("rescuePrice", 4500); // cambiar el precio sí está permitido
        send(put(BASE + "/" + listingId), owner, extended).andExpect(status().isOk());
    }

    @Test
    void statusFollowsTheQuantityActiveToSoldOutAndBack() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        Map<String, Object> original = listingBody();
        original.put("publishNow", true);
        UUID listingId = create(owner, original); // total 5
        simulateReserved(listingId, 3);

        Map<String, Object> exactlyReserved = new LinkedHashMap<>(original);
        exactlyReserved.put("quantity", 3); // total == reservado => disponible 0
        send(put(BASE + "/" + listingId), owner, exactlyReserved).andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(0))
                .andExpect(jsonPath("$.status").value("SOLD_OUT"));

        Map<String, Object> restock = new LinkedHashMap<>(original);
        restock.put("quantity", 6);
        send(put(BASE + "/" + listingId), owner, restock).andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQuantity").value(3))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    // ---------- Cancelar ----------

    @Test
    void ownerCancelsAndAnInternalEventIsPublishedOnce() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActive(owner);

        send(post(BASE + "/" + listingId + "/cancel"), owner, Map.of("reason", "Se acabó el producto"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelReason").value("Se acabó el producto"));

        List<ListingCancelledEvent> published = events.stream(ListingCancelledEvent.class)
                .filter(event -> event.listingId().equals(listingId)).toList();
        assertThat(published).hasSize(1);
        assertThat(published.get(0).cancelledByAdmin()).isFalse();
    }

    @Test
    void cancelledListingIsFinalAndNothingCanBeDoneToIt() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActive(owner);
        send(post(BASE + "/" + listingId + "/cancel"), owner, null).andExpect(status().isOk());

        send(post(BASE + "/" + listingId + "/cancel"), owner, null).andExpect(status().isConflict());
        send(post(BASE + "/" + listingId + "/publish"), owner, null).andExpect(status().isConflict());
        send(post(BASE + "/" + listingId + "/pause"), owner, null).andExpect(status().isConflict());
        send(put(BASE + "/" + listingId), owner, listingBody()).andExpect(status().isConflict());
    }

    @Test
    void finishedListingsCannotBeEditedOrCancelled() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        for (String finalStatus : List.of("COMPLETED", "EXPIRED")) {
            UUID listingId = createActive(owner);
            jdbcTemplate.update("UPDATE food_listing SET status = ? WHERE id = ?", finalStatus, listingId);

            send(put(BASE + "/" + listingId), owner, listingBody()).andExpect(status().isConflict());
            send(post(BASE + "/" + listingId + "/cancel"), owner, null).andExpect(status().isConflict());
        }
    }

    // ---------- Aislamiento y moderación ----------

    @Test
    void aListingOfAnotherBusinessRespondsNotFoundOnEveryOperationAndIsLeftUntouched() throws Exception {
        AuthTestClient.Session ownerA = verifiedBusinessOwner();
        AuthTestClient.Session ownerB = verifiedBusinessOwner();
        UUID listingOfA = createActive(ownerA);
        String path = BASE + "/" + listingOfA;

        send(get(path), ownerB, null).andExpect(status().isNotFound());
        send(put(path), ownerB, listingBody()).andExpect(status().isNotFound());
        send(post(path + "/publish"), ownerB, null).andExpect(status().isNotFound());
        send(post(path + "/pause"), ownerB, null).andExpect(status().isNotFound());
        send(post(path + "/cancel"), ownerB, null).andExpect(status().isNotFound());
        send(get(BASE + "/" + UUID.randomUUID()), ownerB, null).andExpect(status().isNotFound()); // inexistente: igual

        assertThat(statusOf(listingOfA)).isEqualTo("ACTIVE");
        send(get(path), ownerA, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Combo de panes del día"));
    }

    @Test
    void listShowsOnlyMyListingsFilteredByStatusAndPaged() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        AuthTestClient.Session other = verifiedBusinessOwner();
        UUID draft = create(owner, listingBody());
        UUID active = createActive(owner);
        UUID foreign = createActive(other);

        send(get(BASE + "?size=50"), owner, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].id", hasItem(draft.toString())))
                .andExpect(jsonPath("$.content[*].id", hasItem(active.toString())))
                .andExpect(jsonPath("$.content[*].id", not(hasItem(foreign.toString()))));

        send(get(BASE + "?status=ACTIVE"), owner, null)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(active.toString()));

        send(get(BASE + "?size=1&page=1"), owner, null)
                .andExpect(jsonPath("$.content", hasSize(1))).andExpect(jsonPath("$.totalPages").value(2));
        send(get(BASE + "?status=NO_EXISTE"), owner, null).andExpect(status().isBadRequest());
    }

    @Test
    void adminModeratesByCancellingWithARequiredReason() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActive(owner);
        AuthTestClient.Session admin = auth.createAdmin();
        String path = "/api/admin/listings/" + listingId + "/cancel";

        send(post(path), admin, Map.of("reason", " ")).andExpect(status().isBadRequest());
        send(post(path), owner, Map.of("reason", "intento")).andExpect(status().isForbidden());
        send(post(path), auth.registerClient(), Map.of("reason", "intento")).andExpect(status().isForbidden());

        send(post(path), admin, Map.of("reason", "Contenido inapropiado")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        List<ListingCancelledEvent> published = events.stream(ListingCancelledEvent.class)
                .filter(event -> event.listingId().equals(listingId)).toList();
        assertThat(published).singleElement().satisfies(event -> assertThat(event.cancelledByAdmin()).isTrue());
        send(post("/api/admin/listings/" + UUID.randomUUID() + "/cancel"), admin, Map.of("reason", "x"))
                .andExpect(status().isNotFound());
    }

    // ---------- Categorías ----------

    @Test
    void publicCategoryCatalogDoesNotExposeTheKgFactor() throws Exception {
        mockMvc.perform(get("/api/public/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].name").value("Panadería"))
                .andExpect(jsonPath("$[0].kgPerUnit").doesNotExist());
    }

    // ---------- Red de seguridad en la BD ----------

    @Test
    void databaseConstraintsRejectInconsistentInventoryEvenIfTheAppFails() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();
        UUID listingId = createActive(owner);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE food_listing SET available_quantity = -1 WHERE id = ?", listingId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE food_listing SET available_quantity = total_quantity + 1 WHERE id = ?", listingId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE food_listing SET is_free = true WHERE id = ?", listingId)) // gratis pero con precio
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE food_listing SET pickup_deadline = pickup_start WHERE id = ?", listingId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
