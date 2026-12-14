package com.macao.gameservice.messages;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;
import com.macao.gameservice.domain.GameSession;
import java.util.List;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ServerMessage.State.class, name = "STATE"),
        @JsonSubTypes.Type(value = ServerMessage.Failure.class, name = "ERROR")
})
public sealed interface ServerMessage {

    record State(PlayerView view, List<Move> legalMoves, List<PlayerInfo> players, GameSession.Turn lastTurn)
            implements ServerMessage {
    }

    record PlayerInfo(String playerId, String name, boolean bot, boolean botControlled) {
    }

    record Failure(String message) implements ServerMessage {
    }
}
