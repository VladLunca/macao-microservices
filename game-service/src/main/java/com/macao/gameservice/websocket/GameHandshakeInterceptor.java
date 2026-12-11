package com.macao.gameservice.websocket;

import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.registry.GameRegistry;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

@Component
public class GameHandshakeInterceptor implements HandshakeInterceptor {

    public static final String USER_ID = "X-User-Id";
    public static final String GAME_ID_ATTRIBUTE = "gameId";
    public static final String PLAYER_ID_ATTRIBUTE = "playerId";

    private final GameRegistry registry;

    public GameHandshakeInterceptor(GameRegistry registry) {
        this.registry = registry;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler handler, Map<String, Object> attributes) {
        String playerId = request.getHeaders().getFirst(USER_ID);
        if (playerId == null || playerId.isBlank()) {
            return reject(response, HttpStatus.UNAUTHORIZED);
        }
        String path = request.getURI().getPath();
        String gameId = path.substring(path.lastIndexOf('/') + 1);

        Optional<GameSession> session = registry.findById(gameId);
        if (session.isEmpty()) {
            return reject(response, HttpStatus.NOT_FOUND);
        }
        if (!session.get().hasPlayer(playerId)) {
            return reject(response, HttpStatus.FORBIDDEN);
        }
        attributes.put(GAME_ID_ATTRIBUTE, gameId);
        attributes.put(PLAYER_ID_ATTRIBUTE, playerId);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler handler, Exception exception) {
    }

    private static boolean reject(ServerHttpResponse response, HttpStatus status) {
        response.setStatusCode(status);
        return false;
    }
}
