package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class GameEndTest {

    @Test
    void emptyingHandWinsAndEndsGame() {
        Game game = game(c(NINE, HEARTS), List.of(c(TWO, HEARTS)), FILLER, FILLER, DRAW_PILE);

        game.play("alice", c(TWO, HEARTS));

        assertThat(game.isFinished()).isTrue();
        assertThat(game.winner()).contains("alice");
        assertThat(game.pendingDraw()).isZero();
        assertThatThrownBy(() -> game.draw("alice")).isInstanceOf(IllegalMoveException.class);
    }
}
