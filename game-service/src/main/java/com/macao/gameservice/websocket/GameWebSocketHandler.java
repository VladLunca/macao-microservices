package com.macao.gameservice.websocket;

import static com.macao.gameservice.websocket.GameHandshakeInterceptor.GAME_ID_ATTRIBUTE;
import static com.macao.gameservice.websocket.GameHandshakeInterceptor.PLAYER_ID_ATTRIBUTE;

import com.macao.engine.game.IllegalMoveException;
import com.macao.engine.move.Move;
import com.macao.gameservice.services.DisconnectTimeouts;
import com.macao.gameservice.services.GameService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class GameWebSocketHandler extends TextWebSocketHandler {

    private final GameService gameService;
    private final WebSocketGameNotifier notifier;
    private final DisconnectTimeouts timeouts;
    private final JsonMapper jsonMapper;

    public GameWebSocketHandler(GameService gameService, WebSocketGameNotifier notifier,
                                DisconnectTimeouts timeouts, JsonMapper jsonMapper) {
        this.gameService = gameService;
        this.notifier = notifier;
        this.timeouts = timeouts;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession socket) {
        notifier.connect(gameService.get(gameId(socket)), playerId(socket), socket);
        timeouts.connected(gameId(socket), playerId(socket));
    }

    @Override
    protected void handleTextMessage(WebSocketSession socket, TextMessage message) {
        String gameId = gameId(socket);
        String playerId = playerId(socket);
        Move move;
        try {
            move = jsonMapper.readValue(message.getPayload(), Move.class);
        } catch (JacksonException e) {
            notifier.sendError(gameId, playerId, "Invalid message");
            return;
        }
        try {
            gameService.move(gameId, playerId, move);
        } catch (IllegalMoveException e) {
            notifier.sendError(gameId, playerId, e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession socket, CloseStatus status) {
        if (notifier.disconnect(gameId(socket), playerId(socket), socket)) {
            timeouts.disconnected(gameId(socket), playerId(socket));
        }
    }

    private static String gameId(WebSocketSession socket) {
        return (String) socket.getAttributes().get(GAME_ID_ATTRIBUTE);
    }

    private static String playerId(WebSocketSession socket) {
        return (String) socket.getAttributes().get(PLAYER_ID_ATTRIBUTE);
    }
}
