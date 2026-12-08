package com.macao.lobbyservice.domain;

import com.macao.lobbyservice.exceptions.ConflictException;
import com.macao.lobbyservice.exceptions.NotFoundException;
import com.macao.lobbyservice.exceptions.NotHostException;
import java.util.ArrayList;
import java.util.List;

public record Room(
        String id,
        String name,
        int maxPlayers,
        String hostId,
        List<Seat> seats,
        RoomStatus status,
        String gameId,
        long version) {

    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 6;

    public Room {
        seats = List.copyOf(seats);
    }

    public static Room create(String id, String name, int maxPlayers, Seat host) {
        if (maxPlayers < MIN_PLAYERS || maxPlayers > MAX_PLAYERS) {
            throw new IllegalArgumentException("A room has " + MIN_PLAYERS + "-" + MAX_PLAYERS + " seats");
        }
        return new Room(id, name, maxPlayers, host.playerId(), List.of(host), RoomStatus.WAITING, null, 0);
    }

    public Room join(Seat player) {
        requireWaiting();
        if (hasPlayer(player.playerId())) {
            throw new ConflictException("You are already in this room");
        }
        requireFreeSeat();
        return withSeats(append(player));
    }

    public Room leave(String playerId) {
        requireWaiting();
        if (!hasPlayer(playerId)) {
            throw new ConflictException("You are not in this room");
        }
        List<Seat> remaining = without(playerId);
        String newHost = hostId.equals(playerId)
                ? remaining.stream().filter(seat -> !seat.bot()).map(Seat::playerId).findFirst().orElse(null)
                : hostId;
        return new Room(id, name, maxPlayers, newHost, remaining, status, gameId, version);
    }

    public Room addBot(String requesterId) {
        requireWaiting();
        requireHost(requesterId);
        requireFreeSeat();
        int number = 1;
        while (hasPlayer(Seat.bot(number).playerId())) {
            number++;
        }
        return withSeats(append(Seat.bot(number)));
    }

    public Room removeBot(String requesterId, String botId) {
        requireWaiting();
        requireHost(requesterId);
        if (seats.stream().noneMatch(seat -> seat.bot() && seat.playerId().equals(botId))) {
            throw new NotFoundException("No bot " + botId + " in this room");
        }
        return withSeats(without(botId));
    }

    public void requireCanStart(String requesterId) {
        requireWaiting();
        requireHost(requesterId);
        if (seats.size() < MIN_PLAYERS) {
            throw new ConflictException("A game needs at least " + MIN_PLAYERS + " players");
        }
    }

    public Room started(String gameId) {
        return new Room(id, name, maxPlayers, hostId, seats, RoomStatus.STARTED, gameId, version);
    }

    public Room withVersion(long newVersion) {
        return new Room(id, name, maxPlayers, hostId, seats, status, gameId, newVersion);
    }

    public boolean hasPlayer(String playerId) {
        return seats.stream().anyMatch(seat -> seat.playerId().equals(playerId));
    }

    public boolean hasHumans() {
        return seats.stream().anyMatch(seat -> !seat.bot());
    }

    public boolean isFull() {
        return seats.size() >= maxPlayers;
    }

    private void requireWaiting() {
        if (status != RoomStatus.WAITING) {
            throw new ConflictException("The game has already started");
        }
    }

    private void requireHost(String requesterId) {
        if (!hostId.equals(requesterId)) {
            throw new NotHostException();
        }
    }

    private void requireFreeSeat() {
        if (isFull()) {
            throw new ConflictException("The room is full");
        }
    }

    private Room withSeats(List<Seat> newSeats) {
        return new Room(id, name, maxPlayers, hostId, newSeats, status, gameId, version);
    }

    private List<Seat> append(Seat seat) {
        List<Seat> copy = new ArrayList<>(seats);
        copy.add(seat);
        return copy;
    }

    private List<Seat> without(String playerId) {
        return seats.stream().filter(seat -> !seat.playerId().equals(playerId)).toList();
    }
}
