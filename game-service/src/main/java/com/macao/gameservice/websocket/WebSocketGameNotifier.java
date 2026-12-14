package com.macao.gameservice.websocket;

import com.macao.gameservice.domain.GameSession;
import com.macao.gameservice.messages.ServerMessage;
import com.macao.gameservice.notifications.GameNotifier;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import tools.jackson.databind.json.JsonMapper;

@Component
public class WebSocketGameNotifier implements GameNotifier {

    private static final Logger log = LoggerFactory.getLogger(WebSocketGameNotifier.class);
    private static final int SEND_TIME_LIMIT_MS = 5_000;
    private static final int BUFFER_SIZE_LIMIT = 512 * 1024;

    private final JsonMapper jsonMapper;
    private final Map<String, Map<String, WebSocketSession>> connections = new ConcurrentHashMap<>();

    public WebSocketGameNotifier(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public void connect(GameSession session, String playerId, WebSocketSession socket) {
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(socket, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT);
        synchronized (session) {
            WebSocketSession previous = connections
                    .computeIfAbsent(session.gameId(), id -> new ConcurrentHashMap<>())
                    .put(playerId, safe);
            if (previous != null) {
                close(previous, CloseStatus.NORMAL.withReason("Connected from somewhere else"));
            }
            send(safe, stateFor(session, playerId));
        }
    }

    public boolean disconnect(String gameId, String playerId, WebSocketSession socket) {
        boolean[] removed = {false};
        connections.computeIfPresent(gameId, (id, players) -> {
            players.computeIfPresent(playerId, (p, current) -> {
                removed[0] = current.getId().equals(socket.getId());
                return removed[0] ? null : current;
            });
            return players.isEmpty() ? null : players;
        });
        return removed[0];
    }

    @Override
    public void stateChanged(GameSession session) {
        connections.getOrDefault(session.gameId(), Map.of())
                .forEach((playerId, socket) -> send(socket, stateFor(session, playerId)));
    }

    public void sendError(String gameId, String playerId, String message) {
        WebSocketSession socket = connections.getOrDefault(gameId, Map.of()).get(playerId);
        if (socket != null) {
            send(socket, new ServerMessage.Failure(message));
        }
    }

    private static ServerMessage stateFor(GameSession session, String playerId) {
        List<ServerMessage.PlayerInfo> players = session.players().stream()
                .map(player -> new ServerMessage.PlayerInfo(player.playerId(), player.name(), player.bot(),
                        session.isBotControlled(player.playerId())))
                .toList();
        return new ServerMessage.State(session.viewFor(playerId), session.legalMoves(playerId), players,
                session.lastTurn().orElse(null));
    }

    private void send(WebSocketSession socket, ServerMessage message) {
        try {
            socket.sendMessage(new TextMessage(jsonMapper.writeValueAsString(message)));
        } catch (IOException | RuntimeException e) {
            log.warn("Could not send to socket {}: {}", socket.getId(), e.getMessage());
        }
    }

    private static void close(WebSocketSession socket, CloseStatus status) {
        try {
            socket.close(status);
        } catch (IOException e) {
            log.debug("Could not close socket {}", socket.getId(), e);
        }
    }
}
