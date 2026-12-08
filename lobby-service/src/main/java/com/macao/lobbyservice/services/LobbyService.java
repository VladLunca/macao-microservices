package com.macao.lobbyservice.services;

import com.macao.lobbyservice.clients.GameClient;
import com.macao.lobbyservice.domain.Room;
import com.macao.lobbyservice.domain.RoomStatus;
import com.macao.lobbyservice.domain.Seat;
import com.macao.lobbyservice.exceptions.ConcurrentUpdateException;
import com.macao.lobbyservice.exceptions.ConflictException;
import com.macao.lobbyservice.exceptions.NotFoundException;
import com.macao.lobbyservice.repositories.RoomRepository;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Service;

@Service
public class LobbyService {

    private static final int MAX_ATTEMPTS = 3;

    private final RoomRepository rooms;
    private final GameClient games;

    public LobbyService(RoomRepository rooms, GameClient games) {
        this.rooms = rooms;
        this.games = games;
    }

    public List<Room> listWaiting() {
        return rooms.findWaiting().stream()
                .sorted(Comparator.comparing(Room::name).thenComparing(Room::id))
                .toList();
    }

    public Room get(String roomId) {
        return rooms.findById(roomId).orElseThrow(() -> new NotFoundException("No room " + roomId));
    }

    public Room create(Seat host, String name, int maxPlayers) {
        String roomId = UUID.randomUUID().toString();
        claim(host.playerId(), roomId);
        try {
            return rooms.save(Room.create(roomId, name, maxPlayers, host));
        } catch (RuntimeException e) {
            rooms.releasePlayer(host.playerId());
            throw e;
        }
    }

    public Room join(String roomId, Seat player) {
        claim(player.playerId(), roomId);
        try {
            return update(roomId, room -> room.join(player));
        } catch (RuntimeException e) {
            rooms.releasePlayer(player.playerId());
            throw e;
        }
    }

    public void leave(String roomId, String playerId) {
        update(roomId, room -> room.leave(playerId));
        rooms.releasePlayer(playerId);
    }

    public Room addBot(String roomId, String requesterId) {
        return update(roomId, room -> room.addBot(requesterId));
    }

    public Room removeBot(String roomId, String requesterId, String botId) {
        return update(roomId, room -> room.removeBot(requesterId, botId));
    }

    public Room start(String roomId, String requesterId) {
        Room started = update(roomId, room -> {
            room.requireCanStart(requesterId);
            return room.started(games.createGame(room.seats()));
        });
        started.seats().stream()
                .filter(seat -> !seat.bot())
                .forEach(seat -> rooms.releasePlayer(seat.playerId()));
        return started;
    }

    private Room update(String roomId, UnaryOperator<Room> change) {
        for (int attempt = 1; ; attempt++) {
            Room updated = change.apply(get(roomId));
            try {
                if (updated.hasHumans()) {
                    return rooms.save(updated);
                }
                rooms.delete(updated);
                return updated;
            } catch (ConcurrentUpdateException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw new ConflictException("The room is busy, try again");
                }
            }
        }
    }

    private void claim(String playerId, String roomId) {
        if (rooms.claimPlayer(playerId, roomId)) {
            return;
        }
        boolean stillSeated = rooms.findRoomIdOfPlayer(playerId)
                .flatMap(rooms::findById)
                .filter(room -> room.status() == RoomStatus.WAITING && room.hasPlayer(playerId))
                .isPresent();
        if (!stillSeated) {
            rooms.releasePlayer(playerId);
            if (rooms.claimPlayer(playerId, roomId)) {
                return;
            }
        }
        throw new ConflictException("You are already in a room");
    }
}
