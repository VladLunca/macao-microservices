package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;
import com.macao.engine.view.PlayerView;
import com.macao.engine.view.PlayerView.Opponent;
import java.util.List;
import org.junit.jupiter.api.Test;

class ViewForTest {

    private static final List<Card> ALICE = List.of(c(TWO, HEARTS), c(FIVE, SPADES), c(SIX, SPADES));
    private static final List<Card> BOB = List.of(c(KING, HEARTS), c(SIX, DIAMONDS));
    private static final List<Card> CAROL = List.of(c(QUEEN, CLUBS));

    @Test
    void showsOwnHandAndOnlyHowManyCardsTheOthersHave() {
        Game game = game(c(NINE, HEARTS), ALICE, BOB, CAROL, DRAW_PILE);

        PlayerView view = game.viewFor("bob");

        assertThat(view.playerId()).isEqualTo("bob");
        assertThat(view.hand()).containsExactlyElementsOf(BOB);
        assertThat(view.opponents()).extracting(Opponent::cardCount).containsExactly(1, 3);
    }

    @Test
    void listsOpponentsInTurnOrderStartingAfterTheViewer() {
        Game game = game(c(NINE, HEARTS), ALICE, BOB, CAROL, DRAW_PILE);

        assertThat(game.viewFor("alice").opponents()).extracting(Opponent::playerId).containsExactly("bob", "carol");
        assertThat(game.viewFor("bob").opponents()).extracting(Opponent::playerId).containsExactly("carol", "alice");
        assertThat(game.viewFor("carol").opponents()).extracting(Opponent::playerId).containsExactly("alice", "bob");
    }

    @Test
    void showsTheTableAsTheGameSeesIt() {
        Game game = game(c(NINE, HEARTS), ALICE, BOB, CAROL, DRAW_PILE);
        game.play("alice", c(TWO, HEARTS));

        PlayerView view = game.viewFor("bob");

        assertThat(view.topCard()).isEqualTo(c(TWO, HEARTS));
        assertThat(view.activeSuit()).isEqualTo(HEARTS);
        assertThat(view.pendingDraw()).isEqualTo(2);
        assertThat(view.drawPileSize()).isEqualTo(DRAW_PILE.size());
        assertThat(view.currentPlayer()).isEqualTo("bob");
        assertThat(view.isMyTurn()).isTrue();
        assertThat(game.viewFor("alice").isMyTurn()).isFalse();
    }

    @Test
    void hasNoActiveSuitWhileAJokerIsOnTop() {
        Game game = game(c(NINE, HEARTS), List.of(Card.joker(RED_JOKER), c(FIVE, SPADES)), BOB, CAROL, DRAW_PILE);
        game.play("alice", Card.joker(RED_JOKER));

        assertThat(game.viewFor("bob").activeSuit()).isNull();
    }

    @Test
    void isASnapshotThatDoesNotChangeWithTheGame() {
        Game game = game(c(NINE, HEARTS), ALICE, BOB, CAROL, DRAW_PILE);
        PlayerView before = game.viewFor("alice");

        game.play("alice", c(TWO, HEARTS));

        assertThat(before.hand()).containsExactlyElementsOf(ALICE);
        assertThat(before.topCard()).isEqualTo(c(NINE, HEARTS));
        assertThat(before.isMyTurn()).isTrue();
    }

    @Test
    void showsTheWinnerAndNobodysTurnOnceTheGameIsOver() {
        Game game = game(c(NINE, CLUBS), ALICE, BOB, CAROL, DRAW_PILE);
        game.draw("alice");
        game.draw("bob");
        game.play("carol", c(QUEEN, CLUBS));

        PlayerView view = game.viewFor("alice");

        assertThat(view.winner()).isEqualTo("carol");
        assertThat(view.isMyTurn()).isFalse();
        assertThat(game.viewFor("carol").isMyTurn()).isFalse();
    }

    @Test
    void rejectsUnknownPlayers() {
        Game game = game(c(NINE, HEARTS), ALICE, BOB, CAROL, DRAW_PILE);

        assertThatThrownBy(() -> game.viewFor("dave")).isInstanceOf(IllegalArgumentException.class);
    }
}
