package com.rescatto.impact;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class PublicImpactApiTest extends ApiTestBase {

    private Map<String, Object> window(Object... extra) {
        Map<String, Object> overrides = new LinkedHashMap<>();
        overrides.put("pickupStart", Instant.now().plus(Duration.ofHours(3)));
        overrides.put("pickupDeadline", Instant.now().plus(Duration.ofHours(6)));
        for (int index = 0; index < extra.length; index += 2) {
            overrides.put((String) extra[index], extra[index + 1]);
        }
        return overrides;
    }

    private JsonNode impact(String query) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/public/impact" + query))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private UUID reserve(AuthTestClient.Session client, UUID listingId, int quantity) throws Exception {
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

    /** Escenario en una zona única (barrio y ciudad inventados) para poder afirmar valores exactos de esa zona. */
    private record Scenario(String zoneLabel, AuthTestClient.Session organization, UUID oldReservation) {
    }

    private Scenario buildScenario() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AuthTestClient.Session owner = verifiedBusinessOwnerAt("Negocio " + suffix, "BAKERY", 7.1, -73.1,
                "Barrio-" + suffix, "Ciudad-" + suffix);

        // A: panadería (0,15 kg/u): 2 + 1 recogidas, 2 sin recoger (CONFIRMED) y 1 cancelada: solo cuentan 3 unidades.
        UUID a = createActiveListing(owner, window("quantity", 8, "categoryId", 1));
        pickUp(owner, reserve(auth.registerClient(), a, 2));
        UUID second = reserve(auth.registerClient(), a, 1);
        pickUp(owner, second);
        reserve(auth.registerClient(), a, 2); // pendiente: NO cuenta
        AuthTestClient.Session canceller = auth.registerClient();
        UUID cancelled = reserve(canceller, a, 1);
        mockMvc.perform(post("/api/reservations/" + cancelled + "/cancel")
                .header(HttpHeaders.AUTHORIZATION, canceller.bearer())).andExpect(status().isOk());

        // B: gratuita, categoría «Otros» (0,30 kg/u): una organización recoge 3 unidades.
        UUID b = createActiveListing(owner, window("quantity", 4, "categoryId", 8, "free", true,
                "rescuePrice", 0, "originalPrice", null));
        AuthTestClient.Session organization = auth.registerOrganization();
        pickUp(owner, reserve(organization, b, 3));

        return new Scenario("Barrio-" + suffix + ", Ciudad-" + suffix, organization, second);
    }

    @Test
    void impactIsPublicAndCountsOnlyRecoveredReservations() throws Exception {
        JsonNode before = impact("");
        Scenario scenario = buildScenario();
        JsonNode after = impact("");

        JsonNode b = before.get("totals");
        JsonNode a = after.get("totals");
        assertThat(a.get("completedReservations").asLong() - b.get("completedReservations").asLong()).isEqualTo(3);
        assertThat(a.get("unitsRecovered").asLong() - b.get("unitsRecovered").asLong()).isEqualTo(6); // 2 + 1 + 3
        assertThat(a.get("listingsWithRescue").asLong() - b.get("listingsWithRescue").asLong()).isEqualTo(2);
        assertThat(a.get("participatingBusinesses").asLong() - b.get("participatingBusinesses").asLong()).isEqualTo(1);
        assertThat(a.get("participatingOrganizations").asLong() - b.get("participatingOrganizations").asLong()).isEqualTo(1);
        assertThat(a.get("verifiedBusinesses").asLong() - b.get("verifiedBusinesses").asLong()).isEqualTo(1);
        assertThat(scenario.zoneLabel()).isNotBlank();
    }

    @Test
    void theZoneBreakdownIsExactAndKilosFollowTheDocumentedFactors() throws Exception {
        Scenario scenario = buildScenario();

        JsonNode zone = null;
        for (JsonNode candidate : impact("").get("byZone")) {
            if (candidate.get("label").asText().equals(scenario.zoneLabel())) {
                zone = candidate;
            }
        }
        // La zona única aparece si está entre las 12 de mayor impacto; con solo 6 unidades puede quedar fuera
        // si la BD acumula más datos, así que se valida también contra la consulta directa.
        java.math.BigDecimal expectedKg = new java.math.BigDecimal("1.35"); // 3 × 0,15 + 3 × 0,30
        Map<String, Object> direct = jdbcTemplate.queryForMap("""
                SELECT SUM(r.quantity) AS units, SUM(r.quantity * c.kg_per_unit) AS kg
                  FROM reservation r JOIN food_listing l ON l.id = r.listing_id
                  JOIN business b ON b.id = l.business_id JOIN food_category c ON c.id = l.category_id
                 WHERE r.status = 'PICKED_UP' AND b.neighborhood || ', ' || b.city = ?""", scenario.zoneLabel());
        assertThat(((Number) direct.get("units")).longValue()).isEqualTo(6);
        assertThat((java.math.BigDecimal) direct.get("kg")).isEqualByComparingTo(expectedKg);
        if (zone != null) {
            assertThat(zone.get("unitsRecovered").asInt()).isEqualTo(6);
            assertThat(zone.get("estimatedKg").decimalValue()).isEqualByComparingTo("1.4"); // 1,35 -> 1,4
            assertThat(zone.get("businesses").asInt()).isEqualTo(1);
        }
    }

    @Test
    void totalsMatchADirectSqlQueryOverThePlatform() throws Exception {
        buildScenario();

        JsonNode totals = impact("").get("totals");
        Map<String, Object> direct = jdbcTemplate.queryForMap("""
                SELECT COUNT(*) AS reservations, COALESCE(SUM(r.quantity), 0) AS units,
                       COALESCE(SUM(r.quantity * c.kg_per_unit), 0) AS kg
                  FROM reservation r JOIN food_listing l ON l.id = r.listing_id
                  JOIN food_category c ON c.id = l.category_id WHERE r.status = 'PICKED_UP'""");
        assertThat(totals.get("completedReservations").asLong()).isEqualTo(((Number) direct.get("reservations")).longValue());
        assertThat(totals.get("unitsRecovered").asLong()).isEqualTo(((Number) direct.get("units")).longValue());
        assertThat(totals.get("estimatedKg").asDouble())
                .isCloseTo(((java.math.BigDecimal) direct.get("kg")).doubleValue(), org.assertj.core.api.Assertions.within(0.06));
    }

    @Test
    void theWindowParameterOnlyCountsRecentRecoveries() throws Exception {
        Scenario scenario = buildScenario();
        long totalBefore = impact("?days=7").get("totals").get("unitsRecovered").asLong();
        jdbcTemplate.update("UPDATE reservation SET picked_up_at = now() - interval '30 days' WHERE id = ?",
                scenario.oldReservation());

        long afterOld = impact("?days=7").get("totals").get("unitsRecovered").asLong();
        long allTime = impact("").get("totals").get("unitsRecovered").asLong();

        assertThat(totalBefore - afterOld).isEqualTo(1);   // la reserva de 1 unidad salió de la ventana de 7 días
        assertThat(allTime).isGreaterThanOrEqualTo(afterOld + 1);
        assertThat(impact("?days=5000").get("periodDays").asInt()).isEqualTo(3650); // tope
        assertThat(impact("?days=0").get("periodDays").asInt()).isEqualTo(1);
    }

    @Test
    void theMethodologyIsPublishedAndKilosAreLabelledAsAnEstimate() throws Exception {
        JsonNode methodology = impact("").get("methodology");

        assertThat(methodology.get("kgFactors")).hasSize(8);
        assertThat(methodology.get("kgFactors").get(0).get("category").asText()).isEqualTo("Panadería");
        assertThat(methodology.get("kgFactors").get(0).get("kgPerUnit").decimalValue()).isEqualByComparingTo("0.150");
        assertThat(methodology.get("formula").asText()).contains("unidades recogidas");
        assertThat(methodology.get("limitations").asText()).contains("estimación").contains("supuestos")
                .contains("no calcula equivalencias ambientales");
    }

    @Test
    void theFactorsAreDataNotCodeSoChangingOneChangesTheEstimate() throws Exception {
        Scenario scenario = buildScenario();
        try {
            jdbcTemplate.update("UPDATE food_category SET kg_per_unit = 1.000 WHERE id = 1");
            Map<String, Object> direct = jdbcTemplate.queryForMap("""
                    SELECT SUM(r.quantity * c.kg_per_unit) AS kg FROM reservation r
                      JOIN food_listing l ON l.id = r.listing_id JOIN business b ON b.id = l.business_id
                      JOIN food_category c ON c.id = l.category_id
                     WHERE r.status = 'PICKED_UP' AND b.neighborhood || ', ' || b.city = ?""", scenario.zoneLabel());
            assertThat((java.math.BigDecimal) direct.get("kg")).isEqualByComparingTo("3.9"); // 3 × 1,0 + 3 × 0,3
            assertThat(impact("").get("methodology").get("kgFactors").get(0).get("kgPerUnit").decimalValue())
                    .isEqualByComparingTo("1.000");
        } finally {
            jdbcTemplate.update("UPDATE food_category SET kg_per_unit = 0.150 WHERE id = 1");
        }
    }

    @Test
    void thePublicResponseNeverExposesPersonalData() throws Exception {
        Scenario scenario = buildScenario();

        String body = mockMvc.perform(get("/api/public/impact")).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("max-age=60")))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("@").doesNotContain("Fundación Prueba").doesNotContain("Persona de Prueba")
                .doesNotContain("email").doesNotContain("pickupCode").doesNotContain(scenario.organization().email());
    }
}
