package com.macao.gameservice.dto;

import com.macao.gameservice.domain.Player;
import jakarta.validation.constraints.NotBlank;

public record SeatRequest(@NotBlank String playerId, @NotBlank String name, boolean bot) {

    public Player toPlayer() {
        return new Player(playerId, name, bot);
    }
}
