package com.rescatto.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rescatto.user.UserRepository;
import java.util.LinkedHashMap;
import java.util.Map;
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

    /** Crea un usuario BUSINESS con su negocio ya VERIFIED (el flujo de verificación se prueba aparte). */
    protected AuthTestClient.Session verifiedBusinessOwner() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        Map<String, Object> business = new LinkedHashMap<>();
        business.put("name", "Negocio Demo Verificado");
        business.put("businessType", "BAKERY");
        business.put("address", "Calle 45 # 30-10");
        business.put("neighborhood", "Cabecera");
        business.put("city", "Bucaramanga");
        business.put("latitude", 7.1193);
        business.put("longitude", -73.1227);
        mockMvc.perform(post("/api/businesses/me")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(business)))
                .andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE business SET verification_status = 'VERIFIED', verified_at = now() "
                + "WHERE owner_id = ?", owner.userId());
        return owner;
    }
}
