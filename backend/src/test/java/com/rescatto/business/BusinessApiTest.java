package com.rescatto.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class BusinessApiTest extends ApiTestBase {

    private Map<String, Object> businessBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "Panadería Demo La Cabecera");
        body.put("description", "Negocio ficticio para pruebas");
        body.put("businessType", "BAKERY");
        body.put("address", "Calle 45 # 30-10");
        body.put("neighborhood", "Cabecera");
        body.put("city", "Bucaramanga");
        body.put("latitude", 7.1193);
        body.put("longitude", -73.1227);
        body.put("phone", "300 123 4567");
        body.put("openingHours", "Lun-Sáb 6:00-19:00");
        return body;
    }

    private ResultActions register(AuthTestClient.Session owner, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/businesses/me")
                .header(HttpHeaders.AUTHORIZATION, owner.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private UUID registerBusinessOf(AuthTestClient.Session owner) throws Exception {
        String body = register(owner, businessBody()).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(body).get("id").asText());
    }

    private ResultActions adminPost(AuthTestClient.Session admin, UUID businessId, String action, Object body)
            throws Exception {
        var request = post("/api/admin/businesses/" + businessId + "/" + action)
                .header(HttpHeaders.AUTHORIZATION, admin.bearer());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mockMvc.perform(request);
    }

    // ---------- Registro y edición por el dueño ----------

    @Test
    void businessOwnerRegistersAnEstablishmentThatStartsPending() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();

        register(owner, businessBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.name").value("Panadería Demo La Cabecera"))
                .andExpect(jsonPath("$.latitude").value(7.1193));

        mockMvc.perform(get("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));
    }

    @Test
    void ownerCannotRegisterTwoBusinesses() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        register(owner, businessBody()).andExpect(status().isCreated());

        register(owner, businessBody()).andExpect(status().isConflict());
    }

    @Test
    void getMineWithoutABusinessIsNotFound() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();

        mockMvc.perform(get("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyBusinessRoleCanUseBusinessEndpoints() throws Exception {
        AuthTestClient.Session client = auth.registerClient();
        AuthTestClient.Session admin = auth.createAdmin();

        register(client, businessBody()).andExpect(status().isForbidden());
        register(admin, businessBody()).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/businesses/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void validatesCoordinatesPhoneAndImageUrl() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();

        Map<String, Object> outsideColombia = businessBody();
        outsideColombia.put("latitude", 40.4);
        outsideColombia.put("longitude", -3.7); // Madrid
        register(owner, outsideColombia).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.latitude").exists())
                .andExpect(jsonPath("$.errors.longitude").exists());

        Map<String, Object> dangerousImage = businessBody();
        dangerousImage.put("imageUrl", "javascript:alert(1)");
        register(owner, dangerousImage).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.imageUrl").exists());

        Map<String, Object> noName = businessBody();
        noName.put("name", " ");
        register(owner, noName).andExpect(status().isBadRequest());

        Map<String, Object> allowedImage = businessBody();
        allowedImage.put("imageUrl", "https://images.unsplash.com/photo-demo");
        register(owner, allowedImage).andExpect(status().isCreated());
    }

    @Test
    void ownerEditsTheirBusinessButCannotChangeTheVerificationStatus() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        registerBusinessOf(owner);

        Map<String, Object> edited = businessBody();
        edited.put("name", "Nombre Editado");
        edited.put("verificationStatus", "VERIFIED"); // intento de autoverificarse
        edited.put("verifiedBy", UUID.randomUUID().toString());

        mockMvc.perform(put("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(edited)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nombre Editado"))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));
    }

    @Test
    void eachOwnerOnlySeesAndEditsTheirOwnBusiness() throws Exception {
        AuthTestClient.Session ownerA = auth.registerBusiness();
        AuthTestClient.Session ownerB = auth.registerBusiness();
        UUID businessA = registerBusinessOf(ownerA);
        UUID businessB = registerBusinessOf(ownerB);

        Map<String, Object> edited = businessBody();
        edited.put("name", "Solo cambia el de A");
        mockMvc.perform(put("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, ownerA.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(edited)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(businessA.toString()));

        mockMvc.perform(get("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, ownerB.bearer()))
                .andExpect(jsonPath("$.id").value(businessB.toString()))
                .andExpect(jsonPath("$.name").value("Panadería Demo La Cabecera"));
    }

    // ---------- Verificación por el admin ----------

    @Test
    void adminVerifiesAPendingBusinessAndItIsRecordedWhoAndWhen() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        UUID businessId = registerBusinessOf(owner);
        AuthTestClient.Session admin = auth.createAdmin();

        adminPost(admin, businessId, "verify", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.business.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.business.verifiedAt").isNotEmpty())
                .andExpect(jsonPath("$.verifiedBy").value(admin.userId().toString()))
                .andExpect(jsonPath("$.ownerEmail").value(owner.email()));

        mockMvc.perform(get("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer()))
                .andExpect(jsonPath("$.verificationStatus").value("VERIFIED"));
    }

    @Test
    void verifyingTwiceIsAConflict() throws Exception {
        UUID businessId = registerBusinessOf(auth.registerBusiness());
        AuthTestClient.Session admin = auth.createAdmin();

        adminPost(admin, businessId, "verify", null).andExpect(status().isOk());
        adminPost(admin, businessId, "verify", null).andExpect(status().isConflict());
    }

    @Test
    void rejectRequiresAReasonWhichTheOwnerCanSee() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        UUID businessId = registerBusinessOf(owner);
        AuthTestClient.Session admin = auth.createAdmin();

        adminPost(admin, businessId, "reject", Map.of("reason", " ")).andExpect(status().isBadRequest());
        adminPost(admin, businessId, "reject", null).andExpect(status().isBadRequest());

        adminPost(admin, businessId, "reject", Map.of("reason", "La dirección no coincide con el local."))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.business.verificationStatus").value("REJECTED"));

        mockMvc.perform(get("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer()))
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"))
                .andExpect(jsonPath("$.statusReason").value("La dirección no coincide con el local."));
    }

    @Test
    void correctingARejectedBusinessSendsItBackToTheQueue() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        UUID businessId = registerBusinessOf(owner);
        AuthTestClient.Session admin = auth.createAdmin();
        adminPost(admin, businessId, "reject", Map.of("reason", "Falta información.")).andExpect(status().isOk());

        Map<String, Object> corrected = businessBody();
        corrected.put("description", "Ahora con más detalle");
        mockMvc.perform(put("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(corrected)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.statusReason").doesNotExist());

        adminPost(admin, businessId, "verify", null).andExpect(status().isOk());
    }

    @Test
    void suspendedBusinessCannotEditAndAdminCanReactivateIt() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        UUID businessId = registerBusinessOf(owner);
        AuthTestClient.Session admin = auth.createAdmin();
        adminPost(admin, businessId, "verify", null).andExpect(status().isOk());

        adminPost(admin, businessId, "suspend", Map.of("reason", "Reportes de clientes.")).andExpect(status().isOk())
                .andExpect(jsonPath("$.business.verificationStatus").value("SUSPENDED"));

        mockMvc.perform(put("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(businessBody())))
                .andExpect(status().isForbidden());

        adminPost(admin, businessId, "reactivate", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.business.verificationStatus").value("VERIFIED"));
    }

    @Test
    void invalidTransitionsAreConflicts() throws Exception {
        UUID businessId = registerBusinessOf(auth.registerBusiness());
        AuthTestClient.Session admin = auth.createAdmin();

        // PENDING: no se puede suspender ni "reactivar" (eso sería saltarse la verificación).
        adminPost(admin, businessId, "suspend", Map.of("reason", "x")).andExpect(status().isConflict());
        adminPost(admin, businessId, "reactivate", null).andExpect(status().isConflict());

        adminPost(admin, businessId, "verify", null).andExpect(status().isOk());
        adminPost(admin, businessId, "reactivate", null).andExpect(status().isConflict()); // VERIFIED
        adminPost(admin, businessId, "reject", Map.of("reason", "x")).andExpect(status().isConflict());

        adminPost(admin, businessId, "suspend", Map.of("reason", "x")).andExpect(status().isOk());
        // SUSPENDED: "verify" no levanta la suspensión; para eso está "reactivate".
        adminPost(admin, businessId, "verify", null).andExpect(status().isConflict());
    }

    @Test
    void unknownBusinessIsNotFoundForTheAdmin() throws Exception {
        AuthTestClient.Session admin = auth.createAdmin();

        adminPost(admin, UUID.randomUUID(), "verify", null).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/admin/businesses/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonAdminsCannotUseAdminBusinessEndpoints() throws Exception {
        UUID businessId = registerBusinessOf(auth.registerBusiness());
        AuthTestClient.Session client = auth.registerClient();
        AuthTestClient.Session otherOwner = auth.registerBusiness();

        for (AuthTestClient.Session intruder : List.of(client, otherOwner)) {
            mockMvc.perform(get("/api/admin/businesses").header(HttpHeaders.AUTHORIZATION, intruder.bearer()))
                    .andExpect(status().isForbidden());
            adminPost(intruder, businessId, "verify", null).andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/admin/businesses")).andExpect(status().isUnauthorized());
        assertThat(jdbcTemplate.queryForObject("SELECT verification_status FROM business WHERE id = ?",
                String.class, businessId)).isEqualTo("PENDING");
    }

    @Test
    void adminListsBusinessesFilteredByStatusOldestFirst() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        UUID pendingId = registerBusinessOf(owner);
        UUID verifiedId = registerBusinessOf(auth.registerBusiness());
        AuthTestClient.Session admin = auth.createAdmin();
        adminPost(admin, verifiedId, "verify", null).andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/businesses?status=PENDING&size=50")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].business.id", hasItem(pendingId.toString())))
                .andExpect(jsonPath("$.content[*].business.id", not(hasItem(verifiedId.toString()))))
                .andExpect(jsonPath("$.page").value(0));

        mockMvc.perform(get("/api/admin/businesses?status=NO_EXISTE")
                        .header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void twoAdminsVerifyingAtTheSameTimeOnlyOneWins() throws Exception {
        UUID businessId = registerBusinessOf(auth.registerBusiness());
        AuthTestClient.Session adminOne = auth.createAdmin();
        AuthTestClient.Session adminTwo = auth.createAdmin();

        CountDownLatch startTogether = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = pool.submit(() -> {
                startTogether.await();
                return adminPost(adminOne, businessId, "verify", null).andReturn().getResponse().getStatus();
            });
            Future<Integer> second = pool.submit(() -> {
                startTogether.await();
                return adminPost(adminTwo, businessId, "verify", null).andReturn().getResponse().getStatus();
            });
            startTogether.countDown();

            assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(200, 409);
        } finally {
            pool.shutdownNow();
        }
    }
}
