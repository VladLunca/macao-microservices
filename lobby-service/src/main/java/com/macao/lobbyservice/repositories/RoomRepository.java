package com.macao.lobbyservice.repositories;

import com.macao.lobbyservice.domain.Room;
import java.util.List;
import java.util.Optional;

public interface RoomRepository {

    Optional<Room> findById(String roomId);

    List<Room> findWaiting();

    Room save(Room room);

    void delete(Room room);

    boolean claimPlayer(String playerId, String roomId);

    void releasePlayer(String playerId);

    Optional<String> findRoomIdOfPlayer(String playerId);
}
