package com.macao.lobbyservice.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.lobbyservice.exceptions.ConflictException;
import com.macao.lobbyservice.exceptions.NotFoundException;
import com.macao.lobbyservice.exceptions.NotHostException;
import org.junit.jupiter.api.Test;

class RoomTest {

    private static final Seat ANA = Seat.human("1", "ana");
    private static final Seat BOB = Seat.human("2", "bob");
    private static final Seat CARO = Seat.human("3", "caro");

    private final Room room = Room.create("r1", "Masa lui Ana", 3, ANA);

    @Test
    void theCreatorIsTheHostAndSitsFirst() {
        assertThat(room.hostId()).isEqualTo("1");
        assertThat(room.seats()).containsExactly(ANA);
        assertThat(room.status()).isEqualTo(RoomStatus.WAITING);
    }

    @Test
    void rejectsSeatCountsOutsideTheGameLimits() {
        assertThatThrownBy(() -> Room.create("r", "x", 1, ANA)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Room.create("r", "x", 7, ANA)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void playersSitInTheOrderTheyJoin() {
        Room full = room.join(BOB).join(CARO);

        assertThat(full.seats()).containsExactly(ANA, BOB, CARO);
        assertThat(full.isFull()).isTrue();
    }

    @Test
    void doesNotChangeTheOriginal() {
        room.join(BOB);

        assertThat(room.seats()).containsExactly(ANA);
    }

    @Test
    void rejectsJoiningAFullRoom() {
        Room full = room.join(BOB).join(CARO);

        assertThatThrownBy(() -> full.join(Seat.human("4", "dan")))
                .isInstanceOf(ConflictException.class).hasMessage("The room is full");
    }

    @Test
    void rejectsJoiningTwice() {
        assertThatThrownBy(() -> room.join(ANA)).isInstanceOf(ConflictException.class);
    }

    @Test
    void hostLeavingPassesTheRoomToTheNextHumanNotToABot() {
        Room left = room.addBot("1").join(BOB).leave("1");

        assertThat(left.hostId()).isEqualTo("2");
        assertThat(left.seats()).extracting(Seat::playerId).containsExactly("bot-1", "2");
    }

    @Test
    void aRoomWithOnlyBotsHasNoHumansLeft() {
        Room left = room.addBot("1").leave("1");

        assertThat(left.hasHumans()).isFalse();
        assertThat(left.hostId()).isNull();
    }

    @Test
    void rejectsLeavingARoomYouAreNotIn() {
        assertThatThrownBy(() -> room.leave("2")).isInstanceOf(ConflictException.class);
    }

    @Test
    void botsGetTheFirstFreeNumber() {
        Room withBots = room.addBot("1").addBot("1");
        assertThat(withBots.seats()).extracting(Seat::name).containsExactly("ana", "Bot 1", "Bot 2");

        Room refilled = withBots.removeBot("1", "bot-1").addBot("1");
        assertThat(refilled.seats()).extracting(Seat::playerId).containsExactly("1", "bot-2", "bot-1");
    }

    @Test
    void onlyTheHostManagesBots() {
        Room withBob = room.join(BOB);

        assertThatThrownBy(() -> withBob.addBot("2")).isInstanceOf(NotHostException.class);
        assertThatThrownBy(() -> withBob.addBot("1").removeBot("2", "bot-1")).isInstanceOf(NotHostException.class);
    }

    @Test
    void rejectsBotsInAFullRoom() {
        Room full = room.addBot("1").addBot("1");

        assertThatThrownBy(() -> full.addBot("1")).isInstanceOf(ConflictException.class);
    }

    @Test
    void rejectsRemovingABotThatIsNotThere() {
        assertThatThrownBy(() -> room.removeBot("1", "bot-1")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> room.join(BOB).removeBot("1", "2")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void theHostStartsOnceThereAreTwoPlayers() {
        Room ready = room.addBot("1");

        assertThatCode(() -> ready.requireCanStart("1")).doesNotThrowAnyException();
        Room started = ready.started("game-1");
        assertThat(started.status()).isEqualTo(RoomStatus.STARTED);
        assertThat(started.gameId()).isEqualTo("game-1");
    }

    @Test
    void cannotStartAlone() {
        assertThatThrownBy(() -> room.requireCanStart("1")).isInstanceOf(ConflictException.class);
    }

    @Test
    void onlyTheHostStarts() {
        assertThatThrownBy(() -> room.join(BOB).requireCanStart("2")).isInstanceOf(NotHostException.class);
    }

    @Test
    void nothingChangesOnceStarted() {
        Room started = room.join(BOB).started("game-1");

        assertThatThrownBy(() -> started.join(CARO)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> started.leave("2")).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> started.addBot("1")).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> started.requireCanStart("1")).isInstanceOf(ConflictException.class);
    }
}
