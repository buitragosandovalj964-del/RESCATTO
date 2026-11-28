package com.rescatto.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rescatto.user.UserRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** Base para pruebas de API: MockMvc, JDBC directo para verificar la BD y un cliente de autenticación. */
public abstract class ApiTestBase extends IntegrationTestBase {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected AuthTestClient auth;

    @BeforeEach
    void createAuthClient() {
        auth = new AuthTestClient(mockMvc, objectMapper, userRepository, passwordEncoder);
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    /**
     * Lanza todas las tareas A LA VEZ (un latch las suelta juntas) y devuelve sus resultados.
     * Es la base de las pruebas de concurrencia: hilos reales contra PostgreSQL real.
     */
    protected <T> java.util.List<T> runConcurrently(java.util.List<java.util.concurrent.Callable<T>> tasks)
            throws Exception {
        java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(tasks.size());
        try {
            java.util.List<java.util.concurrent.Future<T>> futures = new java.util.ArrayList<>();
            for (java.util.concurrent.Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    go.await();
                    return task.call();
                }));
            }
            go.countDown();
            java.util.List<T> results = new java.util.ArrayList<>();
            for (java.util.concurrent.Future<T> future : futures) {
                results.add(future.get(60, java.util.concurrent.TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    /** Crea un usuario BUSINESS con su negocio ya VERIFIED (el flujo de verificación se prueba aparte). */
    protected AuthTestClient.Session verifiedBusinessOwner() throws Exception {
        return verifiedBusinessOwnerAt("Negocio Demo Verificado", "BAKERY", 7.1193, -73.1227);
    }

    protected AuthTestClient.Session verifiedBusinessOwnerAt(String name, String businessType, double latitude,
            double longitude) throws Exception {
        return verifiedBusinessOwnerAt(name, businessType, latitude, longitude, "Cabecera", "Bucaramanga");
    }

    protected AuthTestClient.Session verifiedBusinessOwnerAt(String name, String businessType, double latitude,
            double longitude, String neighborhood, String city) throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        Map<String, Object> business = new LinkedHashMap<>();
        business.put("name", name);
        business.put("businessType", businessType);
        business.put("address", "Calle 45 # 30-10");
        business.put("neighborhood", neighborhood);
        business.put("city", city);
        business.put("latitude", latitude);
        business.put("longitude", longitude);
        mockMvc.perform(post("/api/businesses/me")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(business)))
                .andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE business SET verification_status = 'VERIFIED', verified_at = now() "
                + "WHERE owner_id = ?", owner.userId());
        return owner;
    }

    /** Publicación ACTIVE lista para reservar; los campos de {@code overrides} reemplazan a los de ejemplo. */
    protected UUID createActiveListing(AuthTestClient.Session owner, Map<String, Object> overrides) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Combo de panes del día");
        body.put("description", "Panes variados del día");
        body.put("categoryId", 1);
        body.put("originalPrice", 12000);
        body.put("rescuePrice", 5000);
        body.put("free", false);
        body.put("quantity", 5);
        body.put("pickupStart", java.time.Instant.now().plus(java.time.Duration.ofHours(1)));
        body.put("pickupDeadline", java.time.Instant.now().plus(java.time.Duration.ofHours(4)));
        body.put("publishNow", true);
        body.putAll(overrides);
        String response = mockMvc.perform(post("/api/businesses/me/listings")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(response).get("id").asText());
    }
}
