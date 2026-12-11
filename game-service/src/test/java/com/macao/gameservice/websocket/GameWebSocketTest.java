package com.macao.gameservice.websocket;

import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.services.GameService;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false", "game.bot-delay=10ms", "game.reconnect-grace=200ms"})
class GameWebSocketTest {

    private static final String DRAW = """
            {"type":"DRAW"}""";

    @LocalServerPort
    private int port;

    @Autowired
    private GameService gameService;

    @Autowired
    private JsonMapper jsonMapper;

    private final List<WebSocketSession> opened = new ArrayList<>();
    private GameSession game;

    @BeforeEach
    void createGame() {
        game = gameService.create(List.of(new Player("1", "ana", false), new Player("2", "bob", false)));
    }

    @AfterEach
    void closeConnections() throws IOException {
        for (WebSocketSession socket : opened) {
            if (socket.isOpen()) {
                socket.close();
            }
        }
    }

    @Test
    void connectingSendsTheCurrentState() throws Exception {
        JsonNode state = connect("1").next();

        assertThat(state.get("type").asString()).isEqualTo("STATE");
        assertThat(state.at("/view/playerId").asString()).isEqualTo("1");
        assertThat(state.at("/view/hand")).hasSize(5);
        assertThat(state.at("/view/myTurn").asBoolean()).isTrue();
        assertThat(state.get("legalMoves")).isNotEmpty();
    }

    @Test
    void aMoveReachesEveryPlayerWithTheirOwnView() throws Exception {
        Client ana = connect("1");
        Client bob = connect("2");
        ana.next();
        bob.next();

        ana.send(DRAW);

        JsonNode anaState = ana.next();
        assertThat(anaState.at("/view/hand")).hasSize(6);
        assertThat(anaState.at("/view/myTurn").asBoolean()).isFalse();
        assertThat(anaState.get("legalMoves")).isEmpty();

        JsonNode bobState = bob.next();
        assertThat(bobState.at("/view/hand")).hasSize(5);
        assertThat(bobState.at("/view/myTurn").asBoolean()).isTrue();
        assertThat(bobState.at("/view/opponents/0/cardCount").asInt()).isEqualTo(6);
    }

    @Test
    void anIllegalMoveIsReportedOnlyToItsPlayer() throws Exception {
        Client ana = connect("1");
        Client bob = connect("2");
        ana.next();
        bob.next();

        bob.send(DRAW);

        assertThat(bob.next().get("type").asString()).isEqualTo("ERROR");
        ana.expectNothing();
        assertThat(game.turns()).isEmpty();
    }

    @Test
    void anInvalidMessageIsReportedAndTheConnectionStaysOpen() throws Exception {
        Client ana = connect("1");
        ana.next();

        ana.send("not json");

        assertThat(ana.next().get("message").asString()).isEqualTo("Invalid message");
        ana.send(DRAW);
        assertThat(ana.next().get("type").asString()).isEqualTo("STATE");
    }

    @Test
    void aStrangerCannotConnect() {
        assertThatThrownBy(() -> connect("stranger")).isInstanceOf(ExecutionException.class);
    }

    @Test
    void connectingAgainReplacesTheOldConnection() throws Exception {
        Client first = connect("1");
        first.next();

        Client second = connect("1");
        assertThat(second.next().get("type").asString()).isEqualTo("STATE");
        assertThat(first.closed.await(5, SECONDS)).isTrue();

        second.send(DRAW);
        assertThat(second.next().at("/view/hand")).hasSize(6);
        first.expectNothing();
        Thread.sleep(400);
        assertThat(game.isBotControlled("1")).isFalse();
    }

    @Test
    void aPlayerWhoLeavesIsReplacedByTheBot() throws Exception {
        Client ana = connect("1");
        Client bob = connect("2");
        ana.next();
        bob.next();

        ana.socket.close();

        JsonNode state = bob.next();
        for (int i = 0; i < 20 && !state.at("/view/myTurn").asBoolean() && state.at("/view/winner").isNull(); i++) {
            state = bob.next();
        }
        assertThat(game.isBotControlled("1")).isTrue();
        assertThat(game.turns()).extracting(GameSession.Turn::playerId).startsWith("1");
    }

    @Test
    void theBotAnswersByItself() throws Exception {
        GameSession withBot = gameService.create(List.of(new Player("1", "ana", false), new Player("bot-1", "Bot 1", true)));
        Client ana = connect("1", withBot);
        ana.next();

        ana.send(DRAW);

        assertThat(ana.next().at("/view/myTurn").asBoolean()).isFalse();
        JsonNode state = ana.next();
        for (int i = 0; i < 20 && !state.at("/view/myTurn").asBoolean() && state.at("/view/winner").isNull(); i++) {
            state = ana.next();
        }
        assertThat(withBot.turns()).extracting(GameSession.Turn::playerId).contains("bot-1");
    }

    private Client connect(String userId) throws Exception {
        return connect(userId, game);
    }

    private Client connect(String userId, GameSession target) throws Exception {
        Client client = new Client();
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add(GameHandshakeInterceptor.USER_ID, userId);
        URI uri = URI.create("ws://localhost:" + port + "/ws/game/" + target.gameId());

        client.socket = new StandardWebSocketClient().execute(client, headers, uri).get(5, SECONDS);
        opened.add(client.socket);
        return client;
    }

    private class Client extends TextWebSocketHandler {

        private final BlockingQueue<JsonNode> received = new LinkedBlockingQueue<>();
        private final CountDownLatch closed = new CountDownLatch(1);
        private WebSocketSession socket;

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            received.add(jsonMapper.readTree(message.getPayload()));
        }

        @Override
        public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
            closed.countDown();
        }

        JsonNode next() throws InterruptedException {
            JsonNode message = received.poll(5, SECONDS);
            assertThat(message).as("a message within 5 seconds").isNotNull();
            return message;
        }

        void expectNothing() throws InterruptedException {
            assertThat(received.poll(300, MILLISECONDS)).isNull();
        }

        void send(String json) throws IOException {
            socket.sendMessage(new TextMessage(json));
        }
    }
}
