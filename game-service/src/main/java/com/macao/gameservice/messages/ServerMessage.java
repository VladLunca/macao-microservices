package com.macao.gameservice.messages;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;
import java.util.List;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ServerMessage.State.class, name = "STATE"),
        @JsonSubTypes.Type(value = ServerMessage.Failure.class, name = "ERROR")
})
public sealed interface ServerMessage {

    record State(PlayerView view, List<Move> legalMoves) implements ServerMessage {
    }

    record Failure(String message) implements ServerMessage {
    }
}
