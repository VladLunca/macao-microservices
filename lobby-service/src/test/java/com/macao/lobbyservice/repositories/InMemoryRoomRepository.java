package com.macao.lobbyservice.repositories;

import com.macao.lobbyservice.domain.Room;
import com.macao.lobbyservice.domain.RoomStatus;
import com.macao.lobbyservice.exceptions.ConcurrentUpdateException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryRoomRepository implements RoomRepository {

    private final Map<String, Room> rooms = new HashMap<>();
    private final Map<String, String> players = new HashMap<>();
    private int conflictsLeft;

    public void failNextWrites(int count) {
        conflictsLeft = count;
    }

    public void expire(String roomId) {
        rooms.remove(roomId);
    }

    @Override
    public Optional<Room> findById(String roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    @Override
    public List<Room> findWaiting() {
        return rooms.values().stream().filter(room -> room.status() == RoomStatus.WAITING).toList();
    }

    @Override
    public Room save(Room room) {
        requireCurrentVersion(room);
        Room saved = room.withVersion(room.version() + 1);
        rooms.put(room.id(), saved);
        return saved;
    }

    @Override
    public void delete(Room room) {
        requireCurrentVersion(room);
        rooms.remove(room.id());
    }

    @Override
    public boolean claimPlayer(String playerId, String roomId) {
        return players.putIfAbsent(playerId, roomId) == null;
    }

    @Override
    public void releasePlayer(String playerId) {
        players.remove(playerId);
    }

    @Override
    public Optional<String> findRoomIdOfPlayer(String playerId) {
        return Optional.ofNullable(players.get(playerId));
    }

    private void requireCurrentVersion(Room room) {
        if (conflictsLeft > 0) {
            conflictsLeft--;
            throw new ConcurrentUpdateException(room.id());
        }
        long current = findById(room.id()).map(Room::version).orElse(0L);
        if (current != room.version()) {
            throw new ConcurrentUpdateException(room.id());
        }
    }
}
