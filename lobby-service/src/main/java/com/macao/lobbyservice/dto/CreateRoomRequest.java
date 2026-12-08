package com.macao.lobbyservice.dto;

import com.macao.lobbyservice.domain.Room;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRoomRequest(
        @NotBlank @Size(max = 30) String name,
        @Min(Room.MIN_PLAYERS) @Max(Room.MAX_PLAYERS) int maxPlayers) {
}
