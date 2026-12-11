package com.macao.gameservice.json;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.macao.engine.move.Move;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = Move.Play.class, name = "PLAY"),
        @JsonSubTypes.Type(value = Move.Draw.class, name = "DRAW")
})
public interface MoveMixin {
}
