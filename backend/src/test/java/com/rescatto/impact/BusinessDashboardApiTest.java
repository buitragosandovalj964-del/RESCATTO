package com.rescatto.impact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.rescatto.reservation.ReservationExpirationService;
import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class BusinessDashboardApiTest extends ApiTestBase {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Autowired
    private ReservationExpirationService expirationService;

    private Map<String, Object> window(Object... extra) {
        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("pickupStart", Instant.now().plus(Duration.ofHours(3)));
        overrides.put("pickupDeadline", Instant.now().plus(Duration.ofHours(6)));
        for (int index = 0; index < extra.length; index += 2) {
            overrides.put((String) extra[index], extra[index + 1]);
        }
        return overrides;
    }

    private UUID reserve(int quantity, UUID listingId) throws Exception {
        AuthTestClient.Session client = auth.registerClient();
        mockMvc.perform(post("/api/reservations").header(HttpHeaders.AUTHORIZATION, client.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("listingId", listingId.toString(), "quantity", quantity))))
                .andExpect(status().isCreated());
        return jdbcTemplate.queryForObject("SELECT id FROM reservation WHERE listing_id = ? AND client_id = ?",
                UUID.class, listingId, client.userId());
    }

    private void pickUp(AuthTestClient.Session owner, UUID reservationId) throws Exception {
        String code = jdbcTemplate.queryForObject("SELECT pickup_code FROM reservation WHERE id = ?", String.class,
                reservationId);
        mockMvc.perform(post("/api/businesses/me/reservations/" + reservationId + "/pickup")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", code)))).andExpect(status().isOk());
    }

    private void cancel(UUID reservationId) throws Exception {
        UUID clientId = jdbcTemplate.queryForObject("SELECT client_id FROM reservation WHERE id = ?", UUID.class,
                reservationId);
        String email = jdbcTemplate.queryForObject("SELECT email FROM app_user WHERE id = ?", String.class, clientId);
        AuthTestClient.Session client = auth.login(email, AuthTestClient.PASSWORD);
        mockMvc.perform(post("/api/reservations/" + reservationId + "/cancel")
                .header(HttpHeaders.AUTHORIZATION, client.bearer())).andExpect(status().isOk());
    }

    private void moveWindowDaysAgo(UUID listingId, int days) {
        jdbcTemplate.update("UPDATE food_listing SET pickup_start = now() - make_interval(days => ?), "
                + "pickup_deadline = now() - make_interval(days => ?) + interval '3 hours' WHERE id = ?", days, days, listingId);
        // Una ventana que ya terminó no puede tener fecha límite futura: se acerca al pasado inmediato.
        jdbcTemplate.update("UPDATE food_listing SET pickup_deadline = pickup_start + interval '1 hour' WHERE id = ? "
                + "AND pickup_deadline > now()", listingId);
    }

    private JsonNode dashboard(AuthTestClient.Session owner, String query) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/businesses/me/dashboard" + query)
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    /** Arma el escenario descrito en el PRD (R19) y lo devuelve junto a los ids para el cruce con SQL directo. */
    private record Scenario(AuthTestClient.Session owner, UUID l1, UUID l2, UUID l3, UUID old) {
    }

    private Scenario buildScenario() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();

        // L1: 10 unidades, original 12000, rescate 5000, panadería. 3 recogidas, 1 cancelada (2 u.), 1 no recogida (2 u.).
        UUID l1 = createActiveListing(owner, window("name", "Combo L1", "quantity", 10));
        pickUp(owner, reserve(2, l1));
        pickUp(owner, reserve(1, l1));
        cancel(reserve(2, l1));
        reserve(2, l1); // quedará sin recoger
        moveWindowDaysAgo(l1, 3);
        expirationService.runOnce(); // la reserva sin recoger -> EXPIRED y la publicación -> EXPIRED

        // L2: 4 unidades, 3000, sin precio original, bebidas. Se recogen todas -> COMPLETED.
        UUID l2 = createActiveListing(owner, window("name", "Bebida L2", "quantity", 4, "originalPrice", null,
                "rescuePrice", 3000, "categoryId", 5));
        pickUp(owner, reserve(4, l2));
        moveWindowDaysAgo(l2, 1);

        // L3: activa hoy, 5 unidades, 2 reservadas pendientes de recoger.
        UUID l3 = createActiveListing(owner, window("name", "Activa L3", "quantity", 5));
        reserve(2, l3);

        // Fuera de la cohorte: borrador y cancelada.
        createActiveListing(owner, window("name", "Borrador", "publishNow", false));
        UUID cancelled = createActiveListing(owner, window("name", "Cancelada"));
        mockMvc.perform(post("/api/businesses/me/listings/" + cancelled + "/cancel")
                .header(HttpHeaders.AUTHORIZATION, owner.bearer())).andExpect(status().isOk());

        // Antigua (60 días): solo cuenta en una ventana de 90 días.
        UUID old = createActiveListing(owner, window("name", "Antigua", "quantity", 1));
        pickUp(owner, reserve(1, old));
        moveWindowDaysAgo(old, 60);

        return new Scenario(owner, l1, l2, l3, old);
    }

    // ---------------------------------------------------------------------------------------------

    @Test
    void theDashboardMatchesTheHandComputedNumbersForAKnownScenario() throws Exception {
        Scenario scenario = buildScenario();

        JsonNode panel = dashboard(scenario.owner(), "?days=30");

        assertThat(panel.get("periodDays").asInt()).isEqualTo(30);
        assertThat(panel.get("listings").get("active").asInt()).isEqualTo(1);   // L3
        assertThat(panel.get("listings").get("soldOut").asInt()).isZero();
        assertThat(panel.get("listings").get("draft").asInt()).isEqualTo(1);

        JsonNode units = panel.get("units");
        assertThat(units.get("published").asInt()).isEqualTo(19);   // 10 + 4 + 5
        assertThat(units.get("pickedUp").asInt()).isEqualTo(7);     // 3 + 4
        assertThat(units.get("pendingPickup").asInt()).isEqualTo(2);
        assertThat(units.get("noShow").asInt()).isEqualTo(2);
        assertThat(units.get("unsold").asInt()).isEqualTo(5);
        assertThat(units.get("cancelledReservations").asInt()).isEqualTo(1);
        assertThat(units.get("estimatedKg").decimalValue()).isEqualByComparingTo("1.9"); // 0,45 + 1,4 = 1,85 -> 1,9

        // Bloque de publicaciones finalizadas (L1 y L2) y su invariante contable, comprobada sobre la respuesta de la API.
        JsonNode finished = units.get("finished");
        assertThat(finished.get("published").asInt()).isEqualTo(14);
        assertThat(finished.get("pickedUp").asInt()).isEqualTo(7);
        assertThat(finished.get("noShow").asInt()).isEqualTo(2);
        assertThat(finished.get("unsold").asInt()).isEqualTo(5);
        assertThat(finished.get("published").asInt()).isEqualTo(
                finished.get("pickedUp").asInt() + finished.get("noShow").asInt() + finished.get("unsold").asInt());

        assertThat(panel.get("money").get("revenue").decimalValue()).isEqualByComparingTo("27000.00");        // 3×5000 + 4×3000
        assertThat(panel.get("money").get("recoveredValue").decimalValue()).isEqualByComparingTo("48000.00"); // 3×12000 + 4×3000

        // Aprovechamiento: solo publicaciones finalizadas (L1 y L2): 7 recogidas de 14 publicadas.
        assertThat(panel.get("utilizationPercent").decimalValue()).isEqualByComparingTo("50.0");

        assertThat(panel.get("topProducts").get(0).get("name").asText()).isEqualTo("Bebida L2");
        assertThat(panel.get("topProducts").get(0).get("unitsPickedUp").asInt()).isEqualTo(4);
        assertThat(panel.get("topProducts").get(1).get("name").asText()).isEqualTo("Combo L1");
        assertThat(panel.get("byCategory").get(0).get("category").asText()).isEqualTo("Bebidas");
    }

    @Test
    void forFinishedListingsPublishedEqualsPickedUpPlusNoShowPlusUnsold() throws Exception {
        Scenario scenario = buildScenario();

        // Invariante contable verificada con SQL directo sobre las publicaciones finalizadas del escenario.
        Map<String, Object> row = jdbcTemplate.queryForMap("""
                SELECT SUM(l.total_quantity) AS published,
                       COALESCE((SELECT SUM(r.quantity) FROM reservation r WHERE r.listing_id = ANY (?) AND r.status = 'PICKED_UP'), 0) AS picked,
                       COALESCE((SELECT SUM(r.quantity) FROM reservation r WHERE r.listing_id = ANY (?) AND r.status = 'EXPIRED'), 0) AS no_show,
                       SUM(l.available_quantity) AS unsold
                  FROM food_listing l WHERE l.id = ANY (?)""",
                new Object[] {uuidArray(scenario.l1(), scenario.l2()), uuidArray(scenario.l1(), scenario.l2()),
                        uuidArray(scenario.l1(), scenario.l2())});
        long published = ((Number) row.get("published")).longValue();
        long sum = ((Number) row.get("picked")).longValue() + ((Number) row.get("no_show")).longValue()
                + ((Number) row.get("unsold")).longValue();
        assertThat(published).isEqualTo(sum);
    }

    @Test
    void everyIndicatorMatchesADirectSqlQueryOverTheSameData() throws Exception {
        Scenario scenario = buildScenario();
        JsonNode panel = dashboard(scenario.owner(), "?days=30");
        Object[] cohort = {uuidArray(scenario.l1(), scenario.l2(), scenario.l3())};

        long pickedSql = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM reservation WHERE status = 'PICKED_UP' AND listing_id = ANY (?)",
                Long.class, cohort);
        BigDecimal revenueSql = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(unit_price * quantity), 0) FROM reservation WHERE status = 'PICKED_UP' "
                        + "AND listing_id = ANY (?)", BigDecimal.class, cohort);
        long pendingSql = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM reservation WHERE status = 'CONFIRMED' AND listing_id = ANY (?)",
                Long.class, cohort);
        long publishedSql = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(total_quantity), 0) FROM food_listing WHERE id = ANY (?)", Long.class, cohort);

        assertThat(panel.get("units").get("pickedUp").asLong()).isEqualTo(pickedSql);
        assertThat(panel.get("units").get("pendingPickup").asLong()).isEqualTo(pendingSql);
        assertThat(panel.get("units").get("published").asLong()).isEqualTo(publishedSql);
        assertThat(panel.get("money").get("revenue").decimalValue()).isEqualByComparingTo(revenueSql);
    }

    @Test
    void theDailySeriesIsZeroFilledAndPlacesActivityOnTheRightDay() throws Exception {
        Scenario scenario = buildScenario();

        JsonNode daily = dashboard(scenario.owner(), "?days=30").get("daily");

        assertThat(daily).hasSize(30);
        LocalDate today = LocalDate.now(BOGOTA);
        assertThat(daily.get(0).get("date").asText()).isEqualTo(today.minusDays(29).toString());
        assertThat(daily.get(29).get("date").asText()).isEqualTo(today.toString());

        for (JsonNode day : daily) {
            LocalDate date = LocalDate.parse(day.get("date").asText());
            if (date.equals(today.minusDays(3))) {
                assertThat(day.get("unitsPublished").asInt()).isEqualTo(10);
                assertThat(day.get("unitsPickedUp").asInt()).isEqualTo(3);
                assertThat(day.get("revenue").decimalValue()).isEqualByComparingTo("15000");
            } else if (date.equals(today.minusDays(1))) {
                assertThat(day.get("unitsPickedUp").asInt()).isEqualTo(4);
                assertThat(day.get("revenue").decimalValue()).isEqualByComparingTo("12000");
            } else if (date.equals(today)) {
                assertThat(day.get("unitsPublished").asInt()).isEqualTo(5);
                assertThat(day.get("unitsPickedUp").asInt()).isZero();
            } else {
                assertThat(day.get("unitsPublished").asInt()).as(date.toString()).isZero();
            }
        }
    }

    @Test
    void aWiderWindowIncludesOlderListingsAndTheDaysParameterIsClamped() throws Exception {
        Scenario scenario = buildScenario();

        JsonNode ninety = dashboard(scenario.owner(), "?days=90");
        assertThat(ninety.get("units").get("pickedUp").asInt()).isEqualTo(8); // + la antigua
        assertThat(ninety.get("daily")).hasSize(90);

        assertThat(dashboard(scenario.owner(), "?days=1000").get("daily")).hasSize(90);
        assertThat(dashboard(scenario.owner(), "?days=0").get("daily")).hasSize(1);
        assertThat(dashboard(scenario.owner(), "?days=7").get("daily")).hasSize(7);
    }

    @Test
    void aBusinessWithoutActivityGetsZerosAndNoUtilizationInsteadOfAMisleadingZeroPercent() throws Exception {
        AuthTestClient.Session owner = verifiedBusinessOwner();

        JsonNode panel = dashboard(owner, "");

        assertThat(panel.get("units").get("published").asInt()).isZero();
        assertThat(panel.get("units").get("pickedUp").asInt()).isZero();
        assertThat(panel.get("money").get("revenue").decimalValue()).isEqualByComparingTo("0");
        assertThat(panel.get("utilizationPercent").isNull()).isTrue();
        assertThat(panel.get("topProducts")).isEmpty();
        assertThat(panel.get("daily")).hasSize(30);
    }

    @Test
    void eachBusinessOnlySeesItsOwnNumbers() throws Exception {
        buildScenario();
        AuthTestClient.Session other = verifiedBusinessOwner();

        assertThat(dashboard(other, "").get("units").get("pickedUp").asInt()).isZero();
    }

    @Test
    void onlyBusinessesCanReadADashboard() throws Exception {
        mockMvc.perform(get("/api/businesses/me/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/businesses/me/dashboard").header(HttpHeaders.AUTHORIZATION,
                auth.registerClient().bearer())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/businesses/me/dashboard").header(HttpHeaders.AUTHORIZATION,
                auth.createAdmin().bearer())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/businesses/me/dashboard").header(HttpHeaders.AUTHORIZATION,
                auth.registerBusiness().bearer())).andExpect(status().isNotFound()); // aún sin negocio
    }

    private Object uuidArray(UUID... ids) {
        try {
            return jdbcTemplate.getDataSource().getConnection().createArrayOf("uuid", ids);
        } catch (java.sql.SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
