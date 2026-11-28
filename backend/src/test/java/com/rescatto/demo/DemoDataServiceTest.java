package com.rescatto.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "rescatto.demo.days=2")
class DemoDataServiceTest extends ApiTestBase {

    private static final String DEMO = "%@demo.rescatto.app";

    @Autowired
    private DemoDataService demoDataService;

    private int count(String sql, Object... args) {
        return jdbcTemplate.queryForObject(sql, Integer.class, args);
    }

    @Test
    void seedingBuildsCoherentDataIsIdempotentAndRecoversFromAnIncompleteLoad() throws Exception {
        // 1) Primera carga: completa.
        assertThat(demoDataService.seedIfNeeded()).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT value FROM app_metadata WHERE key = 'demo_seed_status'",
                String.class)).isEqualTo("COMPLETE");

        int users = count("SELECT count(*) FROM app_user WHERE email LIKE ?", DEMO);
        int businesses = count("SELECT count(*) FROM business b JOIN app_user u ON u.id = b.owner_id WHERE u.email LIKE ?", DEMO);
        int listings = count("SELECT count(*) FROM food_listing l JOIN business b ON b.id = l.business_id "
                + "JOIN app_user u ON u.id = b.owner_id WHERE u.email LIKE ?", DEMO);
        assertThat(users).isEqualTo(1 /*admin*/ + 10 + 1 /*clientes y fundación*/ + 1 /*restringido*/ + 8 /*negocios*/);
        assertThat(businesses).isEqualTo(8);
        assertThat(count("SELECT count(*) FROM business b JOIN app_user u ON u.id = b.owner_id "
                + "WHERE u.email LIKE ? AND b.verification_status = 'PENDING'", DEMO)).isEqualTo(1); // cola del admin
        assertThat(listings).isGreaterThan(10);

        // 2) Coherencia: el inventario de cada publicación demo cuadra con sus reservas vivas.
        List<Map<String, Object>> broken = jdbcTemplate.queryForList("""
                SELECT l.id FROM food_listing l JOIN business b ON b.id = l.business_id JOIN app_user u ON u.id = b.owner_id
                 WHERE u.email LIKE ? AND l.available_quantity + COALESCE((SELECT SUM(r.quantity) FROM reservation r
                        WHERE r.listing_id = l.id AND r.status IN ('CONFIRMED', 'PICKED_UP', 'EXPIRED')), 0) <> l.total_quantity""", DEMO);
        assertThat(broken).isEmpty();
        // Hay historia real: entregas, vencidas y canceladas.
        assertThat(count("SELECT count(*) FROM reservation WHERE status = 'PICKED_UP' AND client_id IN "
                + "(SELECT id FROM app_user WHERE email LIKE ?)", DEMO)).isGreaterThan(0);
        // Nadie quedó bloqueado por la historia, salvo el cliente pensado para la demo del admin.
        assertThat(count("SELECT count(*) FROM app_user WHERE email LIKE ? AND restricted_until IS NOT NULL", DEMO)).isEqualTo(1);

        // 3) Las cuentas de acceso rápido funcionan de verdad (login real por la API).
        for (String email : List.of("cliente@demo.rescatto.app", "negocio@demo.rescatto.app", "admin@demo.rescatto.app")) {
            AuthTestClient.Session session = auth.login(email, "Demo1234");
            mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, session.bearer())).andExpect(status().isOk());
        }

        // 4) Idempotente: una segunda llamada no duplica nada.
        assertThat(demoDataService.seedIfNeeded()).isFalse();
        assertThat(count("SELECT count(*) FROM app_user WHERE email LIKE ?", DEMO)).isEqualTo(users);

        // 5) Carga incompleta (p. ej. la máquina se apagó a medias): se detecta, se limpia SOLO lo demo y se rehace.
        AuthTestClient.Session outsider = auth.registerClient(); // dato NO demo: debe sobrevivir a la limpieza
        jdbcTemplate.update("UPDATE app_metadata SET value = 'RUNNING' WHERE key = 'demo_seed_status'");
        assertThat(demoDataService.seedIfNeeded()).isTrue();

        assertThat(count("SELECT count(*) FROM app_user WHERE email LIKE ?", DEMO)).isEqualTo(users); // sin duplicados
        assertThat(count("SELECT count(*) FROM business b JOIN app_user u ON u.id = b.owner_id WHERE u.email LIKE ?", DEMO))
                .isEqualTo(businesses);
        assertThat(count("SELECT count(*) FROM app_user WHERE id = ?", outsider.userId())).isEqualTo(1);
    }
}
