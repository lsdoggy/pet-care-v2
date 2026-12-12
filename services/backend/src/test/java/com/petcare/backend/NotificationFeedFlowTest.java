package com.petcare.backend;

import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationFeedFlowTest {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void onlySentCountsUntilMarkedRead() throws Exception {
        var json = new ObjectMapper();
        String email = UUID.randomUUID() + "@example.test";
        String response = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("inviteCode", TestInvites.issue(jdbc),
                                "email", email, "password", "Secret123!"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String auth = "Bearer " + json.readTree(response).path("accessToken").asText();
        Long user = jdbc.queryForObject("select id from users where email=?", Long.class, email);
        for (String state : new String[]{"pending", "failed", "sent", "read"}) {
            jdbc.update("insert into notifications(user_id,type,title,body,channel_status) values(?,'push',?,'body',?)",
                    user, state, state);
        }
        Long id = jdbc.queryForObject("select id from notifications where user_id=? and channel_status='sent'", Long.class, user);
        String feed = "/api/v1/notifications";
        mvc.perform(get(feed).header("Authorization", auth))
                .andExpect(jsonPath("$[?(@.channelStatus == 'SENT')]").exists());
        mvc.perform(get(feed + "/unread-count").header("Authorization", auth)).andExpect(content().string("1"));
        mvc.perform(post(feed + "/{id}/read", id).header("Authorization", auth))
                .andExpect(jsonPath("$.channelStatus").value("READ"));
        mvc.perform(get(feed + "/unread-count").header("Authorization", auth)).andExpect(content().string("0"));
    }
}
