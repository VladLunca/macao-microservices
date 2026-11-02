package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class GameStartTest {

    @Test
    void dealsFiveCardsAndAPlainStartingCard() {
        Game game = Game.start(List.of("alice", "bob", "carol"), new Random(42));

        Set<Card> all = new HashSet<>();
        for (String player : game.players()) {
            assertThat(game.hand(player)).hasSize(Game.HAND_SIZE);
            all.addAll(game.hand(player));
        }
        all.add(game.topCard());
        assertThat(all).hasSize(3 * Game.HAND_SIZE + 1);
        assertThat(game.drawPileSize()).isEqualTo(54 - all.size());
        assertThat(game.topCard().rank().isSpecial()).isFalse();
        assertThat(game.activeSuit()).contains(game.topCard().suit());
        assertThat(game.currentPlayer()).isEqualTo("alice");
    }

    @Test
    void rejectsWrongPlayerCount() {
        assertThatThrownBy(() -> Game.start(List.of("alice")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Game.start(List.of("a", "b", "c", "d", "e", "f", "g")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsDuplicatePlayers() {
        assertThatThrownBy(() -> Game.start(List.of("alice", "alice")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
