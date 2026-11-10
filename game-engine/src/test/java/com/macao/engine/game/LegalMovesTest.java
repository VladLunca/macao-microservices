package com.macao.engine.game;

import static com.macao.engine.card.Rank.*;
import static com.macao.engine.card.Suit.*;
import static com.macao.engine.game.GameFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.macao.engine.card.Card;
import com.macao.engine.move.Move;
import com.macao.engine.move.Move.Draw;
import com.macao.engine.move.Move.Play;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class LegalMovesTest {

    private static final Card BLACK = Card.joker(BLACK_JOKER);
    private static final Card RED = Card.joker(RED_JOKER);

    @Test
    void playersWaitingForTheirTurnHaveNoMoves() {
        Game game = game(c(NINE, HEARTS), FILLER, List.of(c(KING, HEARTS), c(FIVE, SPADES)), FILLER, DRAW_PILE);

        assertThat(game.legalMoves("bob")).isEmpty();
    }

    @Test
    void nobodyHasMovesOnceTheGameIsOver() {
        Game game = game(c(NINE, HEARTS), List.of(c(KING, HEARTS)), FILLER, FILLER, DRAW_PILE);
        game.play("alice", c(KING, HEARTS));

        assertThat(game.isFinished()).isTrue();
        assertThat(game.legalMoves("bob")).isEmpty();
    }

    @Test
    void unknownPlayersAreRejected() {
        Game game = game(c(NINE, HEARTS), FILLER, FILLER, FILLER, DRAW_PILE);

        assertThatThrownBy(() -> game.legalMoves("dave")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void drawingIsTheOnlyMoveWithoutAPlayableCard() {
        Game game = game(c(NINE, HEARTS), List.of(c(FIVE, SPADES), c(KING, CLUBS)), FILLER, FILLER, DRAW_PILE);

        assertThat(game.legalMoves("alice")).containsExactly(new Draw());
    }

    @Test
    void listsCardsMatchingSuitOrRank() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(KING, HEARTS), c(NINE, SPADES), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        assertThat(game.legalMoves("alice")).containsExactlyInAnyOrder(
                Play.of(c(KING, HEARTS)), Play.of(c(NINE, SPADES)), new Draw());
    }

    @Test
    void underAttackOnlyAttackCardsCanAnswer() {
        Game game = game(c(NINE, HEARTS), List.of(c(TWO, HEARTS), c(FIVE, SPADES)),
                List.of(c(TWO, SPADES), c(THREE, HEARTS), c(KING, HEARTS), BLACK), FILLER, DRAW_PILE);
        game.play("alice", c(TWO, HEARTS));

        assertThat(game.legalMoves("bob")).containsExactlyInAnyOrder(
                Play.of(c(TWO, SPADES)), Play.of(c(THREE, HEARTS)), Play.of(BLACK), new Draw());
    }

    @Test
    void onAJokerOnlyItsColorOrTheOtherJokerCanBePlayed() {
        Game game = game(c(NINE, HEARTS), List.of(BLACK, c(FIVE, SPADES)),
                List.of(c(TWO, CLUBS), c(TWO, HEARTS), RED), FILLER, DRAW_PILE);
        game.play("alice", BLACK);

        assertThat(game.legalMoves("bob")).containsExactlyInAnyOrder(
                Play.of(c(TWO, CLUBS)), chain(c(TWO, CLUBS), c(TWO, HEARTS)), Play.of(RED), new Draw());
    }

    @Test
    void anAceOffersEverySuit() {
        Game game = game(c(NINE, HEARTS), List.of(c(ACE, HEARTS), c(FIVE, SPADES)), FILLER, FILLER, DRAW_PILE);

        assertThat(game.legalMoves("alice")).containsExactlyInAnyOrder(
                new Play(List.of(c(ACE, HEARTS)), CLUBS),
                new Play(List.of(c(ACE, HEARTS)), DIAMONDS),
                new Play(List.of(c(ACE, HEARTS)), HEARTS),
                new Play(List.of(c(ACE, HEARTS)), SPADES),
                new Draw());
    }

    @Test
    void aSevenOffersEveryChainItAllows() {
        Game game = game(c(NINE, CLUBS),
                List.of(c(SEVEN, CLUBS), c(QUEEN, CLUBS), c(QUEEN, HEARTS), BLACK, c(KING, HEARTS)),
                FILLER, FILLER, DRAW_PILE);

        assertThat(game.legalMoves("alice")).containsExactlyInAnyOrder(
                Play.of(c(SEVEN, CLUBS)),
                chain(c(SEVEN, CLUBS), c(QUEEN, CLUBS)),
                chain(c(SEVEN, CLUBS), c(QUEEN, CLUBS), c(QUEEN, HEARTS)),
                chain(c(SEVEN, CLUBS), BLACK),
                Play.of(c(QUEEN, CLUBS)),
                chain(c(QUEEN, CLUBS), c(QUEEN, HEARTS)),
                Play.of(BLACK),
                new Draw());
    }

    @Test
    void cardsOfTheSameRankComeInEveryOrder() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(KING, HEARTS), c(KING, SPADES), c(FIVE, CLUBS)), FILLER, FILLER, DRAW_PILE);

        assertThat(game.legalMoves("alice")).containsExactlyInAnyOrder(
                Play.of(c(KING, HEARTS)),
                chain(c(KING, HEARTS), c(KING, SPADES)),
                new Draw());
    }

    @Test
    void aGroupOfSevensContinuesWithTheSuitOfTheLastSeven() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(QUEEN, SPADES), c(QUEEN, HEARTS)),
                FILLER, FILLER, DRAW_PILE);

        List<Move> moves = game.legalMoves("alice");

        assertThat(moves).contains(
                chain(c(SEVEN, HEARTS), c(SEVEN, SPADES)),
                chain(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(QUEEN, SPADES), c(QUEEN, HEARTS)),
                chain(c(SEVEN, HEARTS), c(QUEEN, HEARTS), c(QUEEN, SPADES)));
        assertThat(moves).doesNotContain(
                chain(c(SEVEN, HEARTS), c(SEVEN, SPADES), c(QUEEN, HEARTS)));
    }

    @Test
    void cardsAfterTheSecondComeInEveryOrder() {
        Game game = game(c(NINE, HEARTS),
                List.of(c(SEVEN, HEARTS), c(KING, HEARTS), c(KING, SPADES), c(KING, DIAMONDS)),
                FILLER, FILLER, DRAW_PILE);

        List<Move> moves = game.legalMoves("alice");

        assertThat(moves).contains(
                chain(c(SEVEN, HEARTS), c(KING, HEARTS), c(KING, SPADES), c(KING, DIAMONDS)),
                chain(c(SEVEN, HEARTS), c(KING, HEARTS), c(KING, DIAMONDS), c(KING, SPADES)));
        assertThat(moves).filteredOn(move -> move instanceof Play play
                        && play.cards().size() >= 2 && play.cards().getFirst().rank() == SEVEN)
                .hasSize(1 + 2 + 2);
    }

    @Test
    void aChainEndingInAnAceOffersEverySuit() {
        Game game = game(c(NINE, SPADES), List.of(c(SEVEN, SPADES), c(ACE, SPADES), c(FIVE, HEARTS)),
                FILLER, FILLER, DRAW_PILE);

        assertThat(game.legalMoves("alice"))
                .filteredOn(move -> move instanceof Play play && play.cards().size() == 2)
                .containsExactlyInAnyOrder(
                        new Play(List.of(c(SEVEN, SPADES), c(ACE, SPADES)), CLUBS),
                        new Play(List.of(c(SEVEN, SPADES), c(ACE, SPADES)), DIAMONDS),
                        new Play(List.of(c(SEVEN, SPADES), c(ACE, SPADES)), HEARTS),
                        new Play(List.of(c(SEVEN, SPADES), c(ACE, SPADES)), SPADES));
    }

    @Test
    void everyListedMoveIsAcceptedByTheGame() {
        List<Supplier<Game>> positions = List.of(
                () -> game(c(NINE, HEARTS),
                        List.of(c(SEVEN, HEARTS), c(ACE, HEARTS), c(ACE, CLUBS), c(KING, HEARTS), c(NINE, SPADES)),
                        FILLER, FILLER, DRAW_PILE),
                () -> attacked(List.of(c(TWO, SPADES), c(THREE, HEARTS), RED, c(SEVEN, HEARTS))),
                () -> game(c(FIVE, CLUBS),
                        List.of(c(SEVEN, CLUBS), BLACK, RED, c(FOUR, CLUBS), c(FOUR, HEARTS)),
                        FILLER, FILLER, DRAW_PILE),
                () -> attacked(List.of(c(TWO, SPADES), c(TWO, CLUBS), c(TWO, DIAMONDS), c(THREE, SPADES))),
                () -> game(c(NINE, SPADES),
                        List.of(c(SEVEN, SPADES), c(SEVEN, HEARTS), c(SEVEN, CLUBS), c(ACE, CLUBS), c(ACE, HEARTS),
                                c(TWO, HEARTS), c(TWO, CLUBS), RED),
                        FILLER, FILLER, DRAW_PILE));

        for (Supplier<Game> position : positions) {
            String player = position.get().currentPlayer();
            for (Move move : position.get().legalMoves(player)) {
                Game game = position.get();
                assertThatCode(() -> game.apply(player, move)).as(move.toString()).doesNotThrowAnyException();
            }
        }
    }

    private static Play chain(Card... cards) {
        return new Play(List.of(cards), null);
    }

    private static Game attacked(List<Card> bob) {
        Game game = game(c(NINE, HEARTS), List.of(c(TWO, HEARTS), c(FIVE, SPADES)), bob, FILLER, DRAW_PILE);
        game.play("alice", c(TWO, HEARTS));
        return game;
    }
}
