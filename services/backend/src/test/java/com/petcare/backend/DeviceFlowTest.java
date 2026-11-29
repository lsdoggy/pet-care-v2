package com.petcare.backend;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.petcare.backend.device.UserDeviceEntity;

import jakarta.persistence.EntityManager;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DeviceFlowTest {

    private static final String DEVICES = "/api/v1/devices";
    private final ObjectMapper json = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void registrationReturnsTheExistingJsonContract() throws Exception {
        String jwt = registerUser();
        String token = "ExponentPushToken[" + UUID.randomUUID() + "]";
        String result = mvc.perform(post(DEVICES + "/register")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("token", " " + token + " ", "platform", "IOS"))))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.tokenPreview").value("Expone…" + token.substring(token.length() - 4)))
                .andExpect(jsonPath("$.platform").value("ios"))
                .andExpect(jsonPath("$.pushEnabled").value(true))
                .andExpect(jsonPath("$.token").doesNotHaveJsonPath())
                .andReturn().getResponse().getContentAsString();

        var device = json.readTree(result);
        assertEquals(6, device.size());
        var createdAt = Instant.parse(device.path("createdAt").asText());
        assertFalse(Instant.parse(device.path("lastSeenAt").asText()).isBefore(createdAt));
        mvc.perform(get(DEVICES).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(device.path("id").asLong()))
                .andExpect(jsonPath("$[0].tokenPreview").value(device.path("tokenPreview").asText()));
    }

    @Test
    void invalidRegistrationKeepsFieldValidationErrors() throws Exception {
        String jwt = registerUser();
        assertInvalidRegistration(jwt, "{}", "token", "Push token must not be empty");
        assertInvalidRegistration(jwt, "{\"token\":null,\"platform\":\"android\"}",
                "token", "Push token must not be empty");
        assertInvalidRegistration(jwt, "{\"token\":\" \",\"platform\":\"android\"}",
                "token", "Push token must not be empty");
        assertInvalidRegistration(jwt, json.writeValueAsString(Map.of("token", "x".repeat(513), "platform", "android")),
                "token", "Push token must be at most 512 characters");
        assertInvalidRegistration(jwt, "{\"token\":\"test-token\"}", "platform", "Platform must not be empty");
        assertInvalidRegistration(jwt, "{\"token\":\"test-token\",\"platform\":null}",
                "platform", "Platform must not be empty");
        assertInvalidRegistration(jwt, "{\"token\":\"test-token\",\"platform\":\"desktop\"}",
                "platform", "Platform must be one of: ios, android, web");
    }

    @Test
    void hibernateCanCreateAndInitializeADeviceProxy() throws Exception {
        String token = "ExponentPushToken[" + UUID.randomUUID() + "]";
        long id = registerDevice(registerUser(), token);

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            var device = entityManager.getReference(UserDeviceEntity.class, id);
            assertFalse(Hibernate.isInitialized(device));
            assertEquals(token, device.getToken());
            assertTrue(Hibernate.isInitialized(device));
        });
    }

    @Test
    void registrationTransfersInstallationAndOldOwnerCannotUnregisterIt() throws Exception {
        String first = registerUser();
        String next = registerUser();
        String token = "ExponentPushToken[" + UUID.randomUUID() + "]";

        long id = registerDevice(first, token);
        assertEquals(id, registerDevice(first, token));
        assertEquals(id, registerDevice(next, token));

        mvc.perform(get(DEVICES).header("Authorization", "Bearer " + first))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(DEVICES + "/" + id).header("Authorization", "Bearer " + first))
                .andExpect(status().isNotFound());
        mvc.perform(delete(DEVICES + "/" + id).header("Authorization", "Bearer " + next))
                .andExpect(status().isNoContent());
        mvc.perform(get(DEVICES).header("Authorization", "Bearer " + next))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void simultaneousFirstRegistrationsReturnTheSameDevice() throws Exception {
        String first = registerUser();
        String next = registerUser();
        String token = "ExponentPushToken[" + UUID.randomUUID() + "]";
        var start = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstId = executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return registerDevice(first, token);
            });
            var nextId = executor.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return registerDevice(next, token);
            });
            assertEquals(firstId.get(20, TimeUnit.SECONDS), nextId.get(20, TimeUnit.SECONDS));
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM user_devices WHERE token = ?",
                Integer.class, token));
    }

    private void assertInvalidRegistration(String jwt, String body, String field, String message) throws Exception {
        mvc.perform(post(DEVICES + "/register")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.details[?(@.field == '%s')].message", field).value(hasItem(message)));
    }

    private long registerDevice(String jwt, String token) throws Exception {
        String result = mvc.perform(post(DEVICES + "/register")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("token", token, "platform", "android"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(result).path("id").asLong();
    }

    private String registerUser() throws Exception {
        String response = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("inviteCode", TestInvites.issue(jdbc),
                                "email", UUID.randomUUID() + "@example.test", "password", "Secret123!"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).path("accessToken").asText();
    }
}
