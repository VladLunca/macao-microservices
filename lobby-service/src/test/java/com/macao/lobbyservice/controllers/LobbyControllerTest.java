package com.macao.lobbyservice.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.macao.lobbyservice.clients.GameClient;
import com.macao.lobbyservice.domain.Seat;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.client.ResourceAccessException;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
@Testcontainers
class LobbyControllerTest {

    @Container
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void redis(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    private static final Seat ANA = Seat.human("1", "ana");
    private static final Seat BOB = Seat.human("2", "bob");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StringRedisTemplate redis;

    @MockitoBean
    private GameClient gameClient;

    @BeforeEach
    void emptyRedis() {
        redis.execute(connection -> {
            connection.serverCommands().flushAll();
            return null;
        }, true);
    }

    @Test
    void createReturnsTheRoomWithTheCallerAsHost() throws Exception {
        mockMvc.perform(createRoom(ANA, "Masa lui Ana", 4))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Masa lui Ana"))
                .andExpect(jsonPath("$.hostId").value("1"))
                .andExpect(jsonPath("$.seats[0].name").value("ana"))
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.full").value(false))
                .andExpect(jsonPath("$.version").doesNotExist());
    }

    @Test
    void createValidatesTheRequest() throws Exception {
        mockMvc.perform(createRoom(ANA, " ", 4)).andExpect(status().isBadRequest());
        mockMvc.perform(createRoom(ANA, "Masa", 7)).andExpect(status().isBadRequest());
    }

    @Test
    void requestsWithoutTheGatewayHeadersAreRejected() throws Exception {
        mockMvc.perform(post("/api/lobby/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Masa\", \"maxPlayers\": 4}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsTheWaitingRooms() throws Exception {
        createdRoomId(ANA, "Masa lui Ana", 4);

        mockMvc.perform(get("/api/lobby/rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Masa lui Ana"));
    }

    @Test
    void unknownRoomIs404() throws Exception {
        mockMvc.perform(get("/api/lobby/rooms/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No room missing"));
    }

    @Test
    void joinAndLeave() throws Exception {
        String roomId = createdRoomId(ANA, "Masa lui Ana", 4);

        mockMvc.perform(as(BOB, post("/api/lobby/rooms/{id}/join", roomId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seats.length()").value(2));
        mockMvc.perform(as(BOB, post("/api/lobby/rooms/{id}/leave", roomId)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/lobby/rooms/{id}", roomId))
                .andExpect(jsonPath("$.seats.length()").value(1));
    }

    @Test
    void joiningAFullRoomIs409() throws Exception {
        String roomId = createdRoomId(ANA, "Masa lui Ana", 2);
        mockMvc.perform(as(BOB, post("/api/lobby/rooms/{id}/join", roomId))).andExpect(status().isOk());

        mockMvc.perform(as(Seat.human("3", "caro"), post("/api/lobby/rooms/{id}/join", roomId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The room is full"));
    }

    @Test
    void onlyTheHostManagesBotsIs403() throws Exception {
        String roomId = createdRoomId(ANA, "Masa lui Ana", 4);
        mockMvc.perform(as(BOB, post("/api/lobby/rooms/{id}/join", roomId))).andExpect(status().isOk());

        mockMvc.perform(as(BOB, post("/api/lobby/rooms/{id}/bots", roomId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Only the host can do this"));
    }

    @Test
    void addAndRemoveABot() throws Exception {
        String roomId = createdRoomId(ANA, "Masa lui Ana", 4);

        mockMvc.perform(as(ANA, post("/api/lobby/rooms/{id}/bots", roomId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seats[1].playerId").value("bot-1"))
                .andExpect(jsonPath("$.seats[1].bot").value(true));
        mockMvc.perform(as(ANA, delete("/api/lobby/rooms/{id}/bots/{botId}", roomId, "bot-1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seats.length()").value(1));
    }

    @Test
    void startCreatesTheGameAndLeavesTheList() throws Exception {
        String roomId = createdRoomId(ANA, "Masa lui Ana", 4);
        mockMvc.perform(as(BOB, post("/api/lobby/rooms/{id}/join", roomId))).andExpect(status().isOk());
        given(gameClient.createGame(any())).willReturn("game-42");

        mockMvc.perform(as(ANA, post("/api/lobby/rooms/{id}/start", roomId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("STARTED"))
                .andExpect(jsonPath("$.gameId").value("game-42"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Seat>> seats = ArgumentCaptor.forClass(List.class);
        verify(gameClient).createGame(seats.capture());
        assertThat(seats.getValue()).containsExactly(ANA, BOB);
        mockMvc.perform(get("/api/lobby/rooms")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void startWhenGameServiceIsDownIs503() throws Exception {
        String roomId = createdRoomId(ANA, "Masa lui Ana", 4);
        mockMvc.perform(as(ANA, post("/api/lobby/rooms/{id}/bots", roomId))).andExpect(status().isOk());
        given(gameClient.createGame(any())).willThrow(new ResourceAccessException("Connection refused"));

        mockMvc.perform(as(ANA, post("/api/lobby/rooms/{id}/start", roomId)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Game service unavailable"));

        mockMvc.perform(get("/api/lobby/rooms/{id}", roomId))
                .andExpect(jsonPath("$.status").value("WAITING"));
    }

    @Test
    void theLastHumanLeavingDeletesTheRoom() throws Exception {
        String roomId = createdRoomId(ANA, "Masa lui Ana", 4);
        mockMvc.perform(as(ANA, post("/api/lobby/rooms/{id}/bots", roomId))).andExpect(status().isOk());

        mockMvc.perform(as(ANA, post("/api/lobby/rooms/{id}/leave", roomId))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/lobby/rooms/{id}", roomId)).andExpect(status().isNotFound());
    }

    private String createdRoomId(Seat host, String name, int maxPlayers) throws Exception {
        String body = mockMvc.perform(createRoom(host, name, maxPlayers))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static MockHttpServletRequestBuilder createRoom(Seat host, String name, int maxPlayers) {
        return as(host, post("/api/lobby/rooms")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"%s\", \"maxPlayers\": %d}".formatted(name, maxPlayers)));
    }

    private static MockHttpServletRequestBuilder as(Seat player, MockHttpServletRequestBuilder request) {
        return request.header(LobbyController.USER_ID, player.playerId())
                .header(LobbyController.USERNAME, player.name());
    }
}
