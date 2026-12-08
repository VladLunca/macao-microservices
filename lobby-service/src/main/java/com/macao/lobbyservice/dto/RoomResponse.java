package com.macao.lobbyservice.dto;

import com.macao.lobbyservice.domain.Room;
import com.macao.lobbyservice.domain.RoomStatus;
import com.macao.lobbyservice.domain.Seat;
import java.util.List;

public record RoomResponse(
        String id,
        String name,
        int maxPlayers,
        String hostId,
        List<Seat> seats,
        RoomStatus status,
        String gameId,
        boolean full) {

    public static RoomResponse from(Room room) {
        return new RoomResponse(room.id(), room.name(), room.maxPlayers(), room.hostId(), room.seats(),
                room.status(), room.gameId(), room.isFull());
    }
}
