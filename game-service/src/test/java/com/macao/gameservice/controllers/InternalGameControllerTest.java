package com.macao.gameservice.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.services.GameService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class InternalGameControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GameService gameService;

    @Test
    void createsAGameFromTheLobbySeats() throws Exception {
        String body = mockMvc.perform(createGame("""
                        [{"playerId":"1","name":"ana","bot":false},
                         {"playerId":"bot-1","name":"Bot 1","bot":true}]"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gameId").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        String gameId = JsonPath.read(body, "$.gameId");
        assertThat(gameService.get(gameId).players()).containsExactly(
                new Player("1", "ana", false),
                new Player("bot-1", "Bot 1", true));
    }

    @Test
    void rejectsTooFewPlayers() throws Exception {
        mockMvc.perform(createGame("""
                        [{"playerId":"1","name":"ana","bot":false}]"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A game needs 2-6 players, got 1"));
    }

    @Test
    void rejectsABlankPlayerId() throws Exception {
        mockMvc.perform(createGame("""
                        [{"playerId":"","name":"ana","bot":false},
                         {"playerId":"2","name":"bob","bot":false}]"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsABodyThatIsNotAList() throws Exception {
        mockMvc.perform(createGame("""
                        {"playerId":"1","name":"ana","bot":false}"""))
                .andExpect(status().isBadRequest());
    }

    private static MockHttpServletRequestBuilder createGame(String json) {
        return post("/internal/games").contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
