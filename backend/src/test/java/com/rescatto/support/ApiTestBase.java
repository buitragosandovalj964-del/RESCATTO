package com.rescatto.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rescatto.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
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
}
