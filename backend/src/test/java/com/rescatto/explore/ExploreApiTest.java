package com.rescatto.explore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.rescatto.location.GeoMath;
import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class ExploreApiTest extends ApiTestBase {

    private static final String PATH = "/api/public/listings";
    private static final Random RANDOM = new Random();

    /** Centro aleatorio por prueba: aísla los datos de cada test aunque compartan la BD. */
    private double centerLatitude;
    private double centerLongitude;

    @BeforeEach
    void pickIsolatedCenter() {
        centerLatitude = 0.5 + RANDOM.nextDouble() * 3.5;      // 0.5 .. 4.0
        centerLongitude = -77.0 + RANDOM.nextDouble() * 7.0;   // -77 .. -70
    }

    private double latitudeNorthOf(double km) {
        return centerLatitude + km / (GeoMath.EARTH_RADIUS_KM * Math.PI / 180);
    }

    private double longitudeEastOf(double km) {
        return centerLongitude + km / (GeoMath.EARTH_RADIUS_KM * Math.PI / 180
                * Math.cos(Math.toRadians(centerLatitude)));
    }

    private AuthTestClient.Session businessNorth(String name, String type, double km) throws Exception {
        return verifiedBusinessOwnerAt(name, type, latitudeNorthOf(km), centerLongitude);
    }

    private String around(String extra) {
        return PATH + "?latitude=" + centerLatitude + "&longitude=" + centerLongitude + "&radiusKm=10"
                + (extra.isEmpty() ? "" : "&" + extra);
    }

    private ResultActions search(String extra) throws Exception {
        return mockMvc.perform(get(around(extra)));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder withCenter(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) {
        return request.param("latitude", String.valueOf(centerLatitude))
                .param("longitude", String.valueOf(centerLongitude)).param("radiusKm", "10");
    }

    private List<String> namesOf(ResultActions result) throws Exception {
        JsonNode content = objectMapper.readTree(result.andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString()).get("content");
        List<String> names = new ArrayList<>();
        content.forEach(node -> names.add(node.get("name").asText()));
        return names;
    }

    private UUID listing(AuthTestClient.Session owner, String name, Map<String, Object> overrides) throws Exception {
        Map<String, Object> merged = new java.util.LinkedHashMap<>(overrides);
        merged.put("name", name);
        return createActiveListing(owner, merged);
    }

    // ---------- Visibilidad ----------

    @Test
    void publicSearchNeedsNoSessionAndExposesOnlyPublicData() throws Exception {
        listing(businessNorth("Panadería Uno", "BAKERY", 1), "Pan visible", Map.of());

        search("").andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].business.name").value("Panadería Uno"))
                .andExpect(jsonPath("$.content[0].category.name").value("Panadería"))
                .andExpect(content().string(not(containsString("cancelReason"))))
                .andExpect(content().string(not(containsString("ownerEmail"))))
                .andExpect(content().string(not(containsString("\"status\""))))
                .andExpect(content().string(not(containsString("statusReason"))));
    }

    @Test
    void onlyActiveInStockUnexpiredListingsOfVerifiedBusinessesAreVisible() throws Exception {
        AuthTestClient.Session owner = businessNorth("Negocio Visible", "BAKERY", 1);
        listing(owner, "Visible", Map.of());
        listing(owner, "Borrador", Map.of("publishNow", false));
        UUID soldOut = listing(owner, "Agotada", Map.of());
        UUID cancelled = listing(owner, "Cancelada", Map.of());
        UUID expired = listing(owner, "Vencida", Map.of());
        UUID noStock = listing(owner, "Sin stock", Map.of());
        jdbcTemplate.update("UPDATE food_listing SET status = 'SOLD_OUT', available_quantity = 0 WHERE id = ?", soldOut);
        jdbcTemplate.update("UPDATE food_listing SET status = 'CANCELLED' WHERE id = ?", cancelled);
        jdbcTemplate.update("UPDATE food_listing SET pickup_start = now() - interval '5 hours', "
                + "pickup_deadline = now() - interval '1 hour' WHERE id = ?", expired);
        jdbcTemplate.update("UPDATE food_listing SET available_quantity = 0 WHERE id = ?", noStock); // ACTIVE pero 0

        assertThat(namesOf(search(""))).containsExactly("Visible");

        for (UUID hidden : List.of(soldOut, cancelled, expired, noStock)) {
            mockMvc.perform(get(PATH + "/" + hidden)).andExpect(status().isNotFound());
        }
    }

    @Test
    void listingsOfPendingOrSuspendedBusinessesAreHidden() throws Exception {
        AuthTestClient.Session pending = businessNorth("Pendiente", "CAFE", 1);
        AuthTestClient.Session suspended = businessNorth("Suspendido", "CAFE", 2);
        AuthTestClient.Session healthy = businessNorth("Sano", "CAFE", 3);
        listing(pending, "De pendiente", Map.of());
        listing(suspended, "De suspendido", Map.of());
        listing(healthy, "De sano", Map.of());
        jdbcTemplate.update("UPDATE business SET verification_status = 'PENDING' WHERE owner_id = ?", pending.userId());
        jdbcTemplate.update("UPDATE business SET verification_status = 'SUSPENDED', status_reason = 'x' "
                + "WHERE owner_id = ?", suspended.userId());

        assertThat(namesOf(search(""))).containsExactly("De sano");
    }

    @Test
    void detailShowsAVisibleListingAndAnUnknownOneIsNotFound() throws Exception {
        UUID id = listing(businessNorth("Con detalle", "RESTAURANT", 2), "Detalle", Map.of("allergens", "Gluten"));

        mockMvc.perform(get(PATH + "/" + id + "?latitude=" + centerLatitude + "&longitude=" + centerLongitude))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Detalle"))
                .andExpect(jsonPath("$.allergens").value("Gluten"))
                .andExpect(jsonPath("$.distanceKm").value(org.hamcrest.Matchers.closeTo(2.0, 0.05)));
        mockMvc.perform(get(PATH + "/" + id)).andExpect(jsonPath("$.distanceKm").doesNotExist());
        mockMvc.perform(get(PATH + "/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    // ---------- Distancia y radio ----------

    @Test
    void distanceComesFromHaversineAndMatchesTheJavaImplementation() throws Exception {
        AuthTestClient.Session owner = businessNorth("A 3.5 km", "BAKERY", 3.5);
        listing(owner, "Medida", Map.of());

        double expected = GeoMath.distanceKm(centerLatitude, centerLongitude, latitudeNorthOf(3.5), centerLongitude);
        search("").andExpect(jsonPath("$.content[0].distanceKm")
                .value(org.hamcrest.Matchers.closeTo(expected, 0.011)));
        assertThat(expected).isCloseTo(3.5, org.assertj.core.api.Assertions.within(0.01));
    }

    @Test
    void resultsAreSortedByDistanceByDefaultAndRadiusExcludesFarOnes() throws Exception {
        listing(businessNorth("Lejos", "BAKERY", 8), "Lejos", Map.of());
        listing(businessNorth("Cerca", "BAKERY", 1), "Cerca", Map.of());
        listing(businessNorth("Medio", "BAKERY", 4), "Medio", Map.of());
        listing(businessNorth("Fuera", "BAKERY", 15), "Fuera del radio", Map.of());

        assertThat(namesOf(search(""))).containsExactly("Cerca", "Medio", "Lejos");
        assertThat(namesOf(mockMvc.perform(get(PATH + "?latitude=" + centerLatitude + "&longitude="
                + centerLongitude + "&radiusKm=5")))).containsExactly("Cerca", "Medio");
    }

    @Test
    void theRadiusIsExactNotJustTheBoundingBoxCorner() throws Exception {
        // Esquina de la caja: 8 km al norte y 8 km al este => 11,3 km del centro (fuera de un radio de 10).
        AuthTestClient.Session corner = verifiedBusinessOwnerAt("Esquina", "BAKERY", latitudeNorthOf(8),
                longitudeEastOf(8));
        // Justo dentro: 9,9 km al norte.
        AuthTestClient.Session inside = businessNorth("Dentro", "BAKERY", 9.9);
        listing(corner, "En la esquina", Map.of());
        listing(inside, "Dentro del radio", Map.of());

        assertThat(namesOf(search(""))).containsExactly("Dentro del radio");
    }

    @Test
    void withoutLocationAllVisibleListingsAreReturnedByDeadline() throws Exception {
        AuthTestClient.Session owner = businessNorth("Sin ubicación", "BAKERY", 1);
        String token = UUID.randomUUID().toString().substring(0, 8);
        listing(owner, "Tarde " + token, Map.of("pickupDeadline", Instant.now().plus(Duration.ofHours(6))));
        listing(owner, "Temprano " + token, Map.of("pickupDeadline", Instant.now().plus(Duration.ofHours(3))));

        assertThat(namesOf(mockMvc.perform(get(PATH + "?q=" + token))))
                .containsExactly("Temprano " + token, "Tarde " + token);
    }

    // ---------- Filtros ----------

    @Test
    void textSearchMatchesNameDescriptionAndBusinessNameIgnoringCase() throws Exception {
        AuthTestClient.Session owner = businessNorth("Panadería La Estrella", "BAKERY", 1);
        listing(owner, "Croissant", Map.of("description", "Hojaldre mantequilla"));
        listing(owner, "Empanada", Map.of("description", "Carne y papa"));

        assertThat(namesOf(search("q=CROISS"))).containsExactly("Croissant");
        assertThat(namesOf(search("q=hojaldre"))).containsExactly("Croissant");
        assertThat(namesOf(search("q=estrella"))).containsExactlyInAnyOrder("Croissant", "Empanada");
        assertThat(namesOf(search("q=nadaquecoincida"))).isEmpty();
    }

    @Test
    void likeWildcardsAndSqlInjectionAreTreatedAsPlainText() throws Exception {
        listing(businessNorth("Seguro", "BAKERY", 1), "Pan 100% integral", Map.of());
        listing(businessNorth("Otro", "BAKERY", 2), "Pan blanco", Map.of());

        // .param() evita que MockMvc vuelva a codificar el texto: el servidor recibe exactamente "100%".
        assertThat(namesOf(mockMvc.perform(withCenter(get(PATH)).param("q", "100%"))))
                .containsExactly("Pan 100% integral");                                  // % literal
        assertThat(namesOf(mockMvc.perform(withCenter(get(PATH)).param("q", "_an")))).isEmpty(); // _ no es comodín
        search("q=" + java.net.URLEncoder.encode("'; DROP TABLE business; --", "UTF-8")).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM business", Integer.class)).isPositive();
    }

    @Test
    void filtersByCategoryFreePriceAndBusinessType() throws Exception {
        AuthTestClient.Session bakery = businessNorth("Panadería", "BAKERY", 1);
        AuthTestClient.Session cafe = businessNorth("Cafetería", "CAFE", 2);
        listing(bakery, "Pan barato", Map.of("rescuePrice", 3000, "categoryId", 1));
        listing(bakery, "Torta cara", Map.of("rescuePrice", 20000, "originalPrice", 30000, "categoryId", 2));
        listing(cafe, "Café gratis", Map.of("free", true, "rescuePrice", 0, "categoryId", 5));

        assertThat(namesOf(search("categoryId=2"))).containsExactly("Torta cara");
        assertThat(namesOf(search("free=true"))).containsExactly("Café gratis");
        assertThat(namesOf(search("free=false"))).containsExactlyInAnyOrder("Pan barato", "Torta cara");
        assertThat(namesOf(search("maxPrice=5000"))).containsExactlyInAnyOrder("Pan barato", "Café gratis");
        assertThat(namesOf(search("businessType=CAFE"))).containsExactly("Café gratis");
    }

    @Test
    void filtersByPickupWindowOverlap() throws Exception {
        AuthTestClient.Session owner = businessNorth("Horarios", "BAKERY", 1);
        Instant base = Instant.now();
        listing(owner, "Mañana temprano", Map.of("pickupStart", base.plus(Duration.ofHours(1)),
                "pickupDeadline", base.plus(Duration.ofHours(3))));
        listing(owner, "Noche", Map.of("pickupStart", base.plus(Duration.ofHours(10)),
                "pickupDeadline", base.plus(Duration.ofHours(12))));

        String window = "pickupFrom=" + base.plus(Duration.ofHours(9)) + "&pickupTo=" + base.plus(Duration.ofHours(13));
        assertThat(namesOf(search(window))).containsExactly("Noche");
        String early = "pickupFrom=" + base + "&pickupTo=" + base.plus(Duration.ofHours(2));
        assertThat(namesOf(search(early))).containsExactly("Mañana temprano");
    }

    // ---------- Orden, paginación y descuento ----------

    @Test
    void sortsByPriceDeadlineAndNewest() throws Exception {
        AuthTestClient.Session owner = businessNorth("Orden", "BAKERY", 1);
        listing(owner, "B media", Map.of("rescuePrice", 5000, "pickupDeadline", Instant.now().plus(Duration.ofHours(5))));
        listing(owner, "A barata", Map.of("rescuePrice", 2000, "pickupDeadline", Instant.now().plus(Duration.ofHours(6))));
        listing(owner, "C cara", Map.of("rescuePrice", 9000, "originalPrice", 15000,
                "pickupDeadline", Instant.now().plus(Duration.ofHours(3))));

        assertThat(namesOf(search("sort=PRICE"))).containsExactly("A barata", "B media", "C cara");
        assertThat(namesOf(search("sort=DEADLINE"))).containsExactly("C cara", "B media", "A barata");
        assertThat(namesOf(search("sort=NEWEST"))).containsExactly("C cara", "A barata", "B media");
    }

    @Test
    void paginatesAndReportsTheTotal() throws Exception {
        AuthTestClient.Session owner = businessNorth("Paginación", "BAKERY", 1);
        for (int index = 1; index <= 5; index++) {
            listing(owner, "Item " + index, Map.of());
        }

        search("size=2&page=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));
        search("size=2&page=2").andExpect(jsonPath("$.content", hasSize(1)));
        search("size=1000").andExpect(jsonPath("$.size").value(50)); // tope de tamaño de página
    }

    @Test
    void discountPercentIsComputedFromTheOriginalPrice() throws Exception {
        AuthTestClient.Session owner = businessNorth("Descuento", "BAKERY", 1);
        listing(owner, "Con descuento", Map.of("originalPrice", 10000, "rescuePrice", 6000));
        Map<String, Object> withoutOriginal = new java.util.HashMap<>();
        withoutOriginal.put("originalPrice", null); // sin precio de referencia
        withoutOriginal.put("rescuePrice", 6000);
        listing(owner, "Sin precio original", withoutOriginal);

        JsonNode content = objectMapper.readTree(search("").andReturn().getResponse().getContentAsString())
                .get("content");
        Map<String, JsonNode> byName = new java.util.HashMap<>();
        content.forEach(node -> byName.put(node.get("name").asText(), node));

        assertThat(byName.get("Con descuento").get("discountPercent").asInt()).isEqualTo(40);
        assertThat(byName.get("Sin precio original").get("discountPercent").isNull()).isTrue();
    }

    // ---------- Validación ----------

    @Test
    void rejectsInvalidSearchParameters() throws Exception {
        for (String invalid : List.of(
                "latitude=4.5",                                  // falta longitude
                "latitude=95&longitude=-73",                     // fuera de rango
                "latitude=4.5&longitude=-73&radiusKm=0",
                "latitude=4.5&longitude=-73&radiusKm=51",
                "maxPrice=-1",
                "sort=DISTANCE",                                 // distancia sin ubicación
                "sort=INVENTADO",
                "businessType=NADA",
                "categoryId=abc",
                "pickupFrom=2026-01-02T00:00:00Z&pickupTo=2026-01-01T00:00:00Z")) {
            mockMvc.perform(get(PATH + "?" + invalid)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void publicSearchWorksEvenWithAnInvalidToken() throws Exception {
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer basura")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }
}
