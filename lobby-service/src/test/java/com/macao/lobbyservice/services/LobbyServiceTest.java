package com.macao.lobbyservice.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.lobbyservice.clients.GameClient;
import com.macao.lobbyservice.domain.Room;
import com.macao.lobbyservice.domain.RoomStatus;
import com.macao.lobbyservice.domain.Seat;
import com.macao.lobbyservice.exceptions.ConflictException;
import com.macao.lobbyservice.exceptions.NotFoundException;
import com.macao.lobbyservice.exceptions.NotHostException;
import com.macao.lobbyservice.repositories.InMemoryRoomRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LobbyServiceTest {

    private static final Seat ANA = Seat.human("1", "ana");
    private static final Seat BOB = Seat.human("2", "bob");
    private static final Seat CARO = Seat.human("3", "caro");

    private final InMemoryRoomRepository rooms = new InMemoryRoomRepository();
    private final List<List<Seat>> createdGames = new ArrayList<>();
    private final GameClient games = seats -> {
        createdGames.add(seats);
        return "game-" + createdGames.size();
    };
    private final LobbyService lobby = new LobbyService(rooms, games);

    @Test
    void createSeatsTheHostAndClaimsThem() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);

        assertThat(room.seats()).containsExactly(ANA);
        assertThat(rooms.findRoomIdOfPlayer("1")).contains(room.id());
    }

    @Test
    void cannotCreateWhileInAnotherRoom() {
        lobby.create(ANA, "Prima", 4);

        assertThatThrownBy(() -> lobby.create(ANA, "A doua", 4))
                .isInstanceOf(ConflictException.class).hasMessage("You are already in a room");
        assertThat(lobby.listWaiting()).hasSize(1);
    }

    @Test
    void ignoresAClaimLeftByAnExpiredRoom() {
        Room expired = lobby.create(ANA, "Prima", 4);
        rooms.expire(expired.id());

        Room room = lobby.create(ANA, "A doua", 4);

        assertThat(rooms.findRoomIdOfPlayer("1")).contains(room.id());
    }

    @Test
    void joinSeatsThePlayer() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);

        Room joined = lobby.join(room.id(), BOB);

        assertThat(joined.seats()).containsExactly(ANA, BOB);
        assertThat(rooms.findRoomIdOfPlayer("2")).contains(room.id());
    }

    @Test
    void aFailedJoinReleasesThePlayer() {
        Room room = lobby.create(ANA, "Masa lui Ana", 2);
        lobby.join(room.id(), BOB);

        assertThatThrownBy(() -> lobby.join(room.id(), CARO)).isInstanceOf(ConflictException.class);

        assertThat(rooms.findRoomIdOfPlayer("3")).isEmpty();
    }

    @Test
    void cannotJoinWhileInAnotherRoom() {
        lobby.create(ANA, "Prima", 4);
        Room other = lobby.create(BOB, "A doua", 4);

        assertThatThrownBy(() -> lobby.join(other.id(), ANA)).isInstanceOf(ConflictException.class);
        assertThat(lobby.get(other.id()).seats()).containsExactly(BOB);
    }

    @Test
    void joiningAnUnknownRoomIsNotFoundAndReleasesThePlayer() {
        assertThatThrownBy(() -> lobby.join("missing", BOB)).isInstanceOf(NotFoundException.class);

        assertThat(rooms.findRoomIdOfPlayer("2")).isEmpty();
    }

    @Test
    void leavingReleasesThePlayer() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);
        lobby.join(room.id(), BOB);

        lobby.leave(room.id(), "2");

        assertThat(lobby.get(room.id()).seats()).containsExactly(ANA);
        assertThat(rooms.findRoomIdOfPlayer("2")).isEmpty();
    }

    @Test
    void theLastHumanLeavingDeletesTheRoom() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);
        lobby.addBot(room.id(), "1");

        lobby.leave(room.id(), "1");

        assertThatThrownBy(() -> lobby.get(room.id())).isInstanceOf(NotFoundException.class);
        assertThat(lobby.listWaiting()).isEmpty();
    }

    @Test
    void retriesWhenTheRoomChangesMeanwhile() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);
        rooms.failNextWrites(2);

        Room joined = lobby.join(room.id(), BOB);

        assertThat(joined.seats()).containsExactly(ANA, BOB);
    }

    @Test
    void givesUpAfterThreeConflicts() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);
        rooms.failNextWrites(3);

        assertThatThrownBy(() -> lobby.join(room.id(), BOB))
                .isInstanceOf(ConflictException.class).hasMessage("The room is busy, try again");
        assertThat(rooms.findRoomIdOfPlayer("2")).isEmpty();
    }

    @Test
    void startCreatesAGameWithTheSeatsInTurnOrder() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);
        lobby.join(room.id(), BOB);
        lobby.addBot(room.id(), "1");

        Room started = lobby.start(room.id(), "1");

        assertThat(createdGames).singleElement().satisfies(seats ->
                assertThat(seats).extracting(Seat::playerId).containsExactly("1", "2", "bot-1"));
        assertThat(started.status()).isEqualTo(RoomStatus.STARTED);
        assertThat(started.gameId()).isEqualTo("game-1");
        assertThat(rooms.findRoomIdOfPlayer("1")).isEmpty();
        assertThat(rooms.findRoomIdOfPlayer("2")).isEmpty();
        assertThat(lobby.listWaiting()).isEmpty();
    }

    @Test
    void noGameIsCreatedWhenSomeoneElseTriesToStart() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);
        lobby.join(room.id(), BOB);

        assertThatThrownBy(() -> lobby.start(room.id(), "2")).isInstanceOf(NotHostException.class);
        assertThat(createdGames).isEmpty();
    }

    @Test
    void aStartRetriedAfterAConflictCreatesAnotherGame() {
        Room room = lobby.create(ANA, "Masa lui Ana", 4);
        lobby.addBot(room.id(), "1");
        rooms.failNextWrites(1);

        Room started = lobby.start(room.id(), "1");

        assertThat(createdGames).hasSize(2);
        assertThat(started.gameId()).isEqualTo("game-2");
    }

    @Test
    void listsWaitingRoomsByName() {
        lobby.create(BOB, "Zebra", 4);
        lobby.create(ANA, "Alfa", 4);

        assertThat(lobby.listWaiting()).extracting(Room::name).containsExactly("Alfa", "Zebra");
    }
}
