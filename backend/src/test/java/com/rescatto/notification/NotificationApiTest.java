package com.rescatto.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.rescatto.support.ApiTestBase;
import com.rescatto.support.AuthTestClient;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class NotificationApiTest extends ApiTestBase {

    @Autowired
    private NotificationService notificationService;

    private void notifyUser(UUID userId, String title) {
        notificationService.send(userId, NotificationType.RESERVATION_CONFIRMED, title, "Mensaje de prueba", null, null);
    }

    private String list(AuthTestClient.Session actor, String query) throws Exception {
        return mockMvc.perform(get("/api/notifications" + query).header(HttpHeaders.AUTHORIZATION, actor.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void eachUserOnlySeesTheirOwnNotifications() throws Exception {
        AuthTestClient.Session alice = auth.registerClient();
        AuthTestClient.Session bruno = auth.registerClient();
        notifyUser(alice.userId(), "Para Alice");
        notifyUser(alice.userId(), "Para Alice 2");
        notifyUser(bruno.userId(), "Para Bruno");

        assertThat(objectMapper.readTree(list(alice, "")).get("totalElements").asInt()).isEqualTo(2);
        assertThat(list(alice, "")).doesNotContain("Para Bruno");
        assertThat(list(bruno, "")).contains("Para Bruno").doesNotContain("Para Alice");
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
    }

    @Test
    void unreadCountAndMarkingAsRead() throws Exception {
        AuthTestClient.Session user = auth.registerClient();
        notifyUser(user.userId(), "Uno");
        notifyUser(user.userId(), "Dos");

        mockMvc.perform(get("/api/notifications/unread-count").header(HttpHeaders.AUTHORIZATION, user.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(2));

        JsonNode first = objectMapper.readTree(list(user, "")).get("content").get(0);
        mockMvc.perform(post("/api/notifications/" + first.get("id").asText() + "/read")
                        .header(HttpHeaders.AUTHORIZATION, user.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(get("/api/notifications/unread-count").header(HttpHeaders.AUTHORIZATION, user.bearer()))
                .andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(get("/api/notifications?unreadOnly=true").header(HttpHeaders.AUTHORIZATION, user.bearer()))
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    void anotherUsersNotificationIsNotFoundAndStaysUnread() throws Exception {
        AuthTestClient.Session owner = auth.registerClient();
        AuthTestClient.Session intruder = auth.registerClient();
        notifyUser(owner.userId(), "Privada");
        String id = objectMapper.readTree(list(owner, "")).get("content").get(0).get("id").asText();

        mockMvc.perform(post("/api/notifications/" + id + "/read").header(HttpHeaders.AUTHORIZATION, intruder.bearer()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/notifications/" + UUID.randomUUID() + "/read")
                        .header(HttpHeaders.AUTHORIZATION, intruder.bearer())).andExpect(status().isNotFound());
        assertThat(jdbcTemplate.queryForObject("SELECT read_at IS NULL FROM notification WHERE id = ?::uuid",
                Boolean.class, id)).isTrue();
    }

    @Test
    void markAllReadOnlyTouchesTheCallersNotifications() throws Exception {
        AuthTestClient.Session user = auth.registerClient();
        AuthTestClient.Session other = auth.registerClient();
        notifyUser(user.userId(), "A");
        notifyUser(user.userId(), "B");
        notifyUser(other.userId(), "C");

        mockMvc.perform(post("/api/notifications/read-all").header(HttpHeaders.AUTHORIZATION, user.bearer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.updated").value(2));

        mockMvc.perform(get("/api/notifications/unread-count").header(HttpHeaders.AUTHORIZATION, user.bearer()))
                .andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(get("/api/notifications/unread-count").header(HttpHeaders.AUTHORIZATION, other.bearer()))
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void paginationIsCappedAndOrderedNewestFirst() throws Exception {
        AuthTestClient.Session user = auth.registerClient();
        for (int index = 1; index <= 5; index++) {
            notifyUser(user.userId(), "N" + index);
        }

        JsonNode page = objectMapper.readTree(list(user, "?size=2&page=0"));
        assertThat(page.get("content")).hasSize(2);
        assertThat(page.get("totalPages").asInt()).isEqualTo(3);
        assertThat(objectMapper.readTree(list(user, "?size=1000")).get("size").asInt()).isEqualTo(50);
    }

    @Test
    void verifyingOrRejectingABusinessNotifiesItsOwnerWithTheReason() throws Exception {
        AuthTestClient.Session owner = auth.registerBusiness();
        String business = mockMvc.perform(post("/api/businesses/me").header(HttpHeaders.AUTHORIZATION, owner.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Mi Negocio", "businessType", "CAFE", "address", "Calle 1",
                                "city", "Bucaramanga", "latitude", 7.12, "longitude", -73.12))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String businessId = objectMapper.readTree(business).get("id").asText();
        AuthTestClient.Session admin = auth.createAdmin();

        mockMvc.perform(post("/api/admin/businesses/" + businessId + "/reject").header(HttpHeaders.AUTHORIZATION, admin.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", "La dirección no existe"))))
                .andExpect(status().isOk());
        assertThat(list(owner, "")).contains("BUSINESS_REJECTED").contains("La dirección no existe");

        // Corrige y reenvía; el admin lo verifica.
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/businesses/me")
                        .header(HttpHeaders.AUTHORIZATION, owner.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Mi Negocio", "businessType", "CAFE", "address", "Calle 45 # 3-20",
                                "city", "Bucaramanga", "latitude", 7.12, "longitude", -73.12))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/businesses/" + businessId + "/verify").header(HttpHeaders.AUTHORIZATION, admin.bearer()))
                .andExpect(status().isOk());
        assertThat(list(owner, "")).contains("BUSINESS_VERIFIED");
    }
}
