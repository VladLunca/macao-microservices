package com.macao.gameservice.websocket;

import static org.assertj.core.api.Assertions.assertThat;

import com.macao.engine.card.RandomShuffler;
import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.domain.Player;
import com.macao.gameservice.registry.InMemoryGameRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class GameHandshakeInterceptorTest {

    private final InMemoryGameRegistry registry = new InMemoryGameRegistry();
    private final GameHandshakeInterceptor interceptor = new GameHandshakeInterceptor(registry);
    private final GameSession game = GameSession.start("g1",
            List.of(new Player("1", "ana", false), new Player("2", "bob", false)),
            new RandomShuffler(new Random(1)));

    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final Map<String, Object> attributes = new HashMap<>();

    GameHandshakeInterceptorTest() {
        registry.save(game);
    }

    @Test
    void aPlayerOfTheGameIsLetIn() {
        assertThat(handshake("/ws/game/g1", "1")).isTrue();

        assertThat(attributes).containsEntry(GameHandshakeInterceptor.GAME_ID_ATTRIBUTE, "g1")
                .containsEntry(GameHandshakeInterceptor.PLAYER_ID_ATTRIBUTE, "1");
    }

    @Test
    void withoutAUserTheHandshakeIsUnauthorized() {
        assertThat(handshake("/ws/game/g1", null)).isFalse();

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void anUnknownGameIsNotFound() {
        assertThat(handshake("/ws/game/missing", "1")).isFalse();

        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void someoneWhoIsNotAtTheTableIsForbidden() {
        assertThat(handshake("/ws/game/g1", "stranger")).isFalse();

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(attributes).isEmpty();
    }

    private boolean handshake(String path, String userId) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        if (userId != null) {
            request.addHeader(GameHandshakeInterceptor.USER_ID, userId);
        }
        return interceptor.beforeHandshake(new ServletServerHttpRequest(request),
                new ServletServerHttpResponse(response), null, attributes);
    }
}
