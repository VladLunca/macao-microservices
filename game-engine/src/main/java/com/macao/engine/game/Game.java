package com.macao.engine.game;

import com.macao.engine.card.Card;
import com.macao.engine.card.Deck;
import com.macao.engine.card.Rank;
import com.macao.engine.card.Suit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * State and rules of a single Macao game.
 *
 * <ul>
 *   <li>A card can be played if it matches the active suit or the rank of the top card.</li>
 *   <li>2, 3, black joker and white joker make the next player draw 2, 3, 5 or 10 cards.
 *       Attacks stack: the attacked player may answer with a matching 2 or 3 or with a joker,
 *       otherwise they draw the whole sum.</li>
 *   <li>Jokers can be played on any card. Only the other joker or cards of the joker's color
 *       can be played on it: black (clubs, spades) on the black joker, red (hearts, diamonds)
 *       on the red one.</li>
 *   <li>4 makes  the next player skip their turn.</li>
 *   <li>7 lets the player add, in the same move, one card of the 7's suit, optionally followed
 *       by the other cards of that rank in any suit (e.g. 7 of clubs, queen of clubs, queen of hearts).
 *       Instead of that card, the joker of the 7's color can follow it.
 *       A 7 played alone makes the player draw one card, even if it was their last card.</li>
 *   <li>Ace changes the active suit to one chosen by the player.</li>
 *   <li>A player who cannot or does not want to play draws one card and the turn passes.</li>
 *   <li>The first player to empty their hand wins.</li>
 * </ul>
 *
 * Not thread-safe: the caller must serialize moves for one game.
 */
public final class Game {

    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 6;
    public static final int HAND_SIZE = 5;

    private final List<String> players;
    private final Map<String, List<Card>> hands = new LinkedHashMap<>();
    private final Deque<Card> drawPile = new ArrayDeque<>();
    private final List<Card> discardPile = new ArrayList<>();
    private final Random random;

    private int currentIndex;
    private Suit activeSuit;
    private int pendingDraw;
    private String winner;

    private Game(List<String> players, Random random) {
        this.players = List.copyOf(players);
        this.random = random;
    }

    public static Game start(List<String> playerIds) {
        return start(playerIds, new Random());
    }

    public static Game start(List<String> playerIds, Random random) {
        if (playerIds.size() < MIN_PLAYERS || playerIds.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "A game needs " + MIN_PLAYERS + "-" + MAX_PLAYERS + " players, got " + playerIds.size());
        }
        if (playerIds.stream().distinct().count() != playerIds.size()) {
            throw new IllegalArgumentException("Player ids must be unique");
        }

        Game game = new Game(playerIds, random);
        List<Card> cards = Deck.standard();
        Collections.shuffle(cards, random);
        game.drawPile.addAll(cards);

        for (String player : game.players) {
            List<Card> hand = new ArrayList<>();
            for (int i = 0; i < HAND_SIZE; i++) {
                hand.add(game.drawPile.pop());
            }
            game.hands.put(player, hand);
        }

        // The starting card must be a plain one, so no player starts under an effect.
        Card first = game.drawPile.pop();
        while (first.rank().isSpecial()) {
            game.drawPile.addLast(first);
            first = game.drawPile.pop();
        }
        game.discardPile.add(first);
        game.activeSuit = first.suit();
        return game;
    }

    /** A game in a fixed state, for tests. The first player in the map moves first. */
    static Game of(Map<String, List<Card>> hands, Card topCard, List<Card> drawPile) {
        Game game = new Game(new ArrayList<>(hands.keySet()), new Random(0));
        hands.forEach((player, hand) -> game.hands.put(player, new ArrayList<>(hand)));
        game.discardPile.add(topCard);
        game.activeSuit = topCard.suit();
        game.drawPile.addAll(drawPile);
        return game;
    }

    /**
     * Plays one or more cards. More than one card is only allowed when the first is a 7: the
     * second must have the suit of the 7, and any further cards the rank of the second. The
     * effect of the last card applies.
     *
     * @param chosenSuit the new active suit, required when the last card is an ace
     */
    public void play(String playerId, List<Card> cards, Suit chosenSuit) {
        requireTurn(playerId);
        if (cards == null || cards.isEmpty()) {
            throw new IllegalMoveException("No cards to play");
        }
        List<Card> hand = hands.get(playerId);
        requireInHand(hand, cards);

        Card first = cards.getFirst();
        if (!canPlay(first)) {
            throw new IllegalMoveException(first + " cannot be played on " + topCard()
                    + (pendingDraw > 0 ? " while under attack" : ""));
        }
        if (cards.size() > 1) {
            if (first.rank() != Rank.SEVEN) {
                throw new IllegalMoveException("Only a 7 lets you play more than one card");
            }
            Card second = cards.get(1);
            boolean follows = second.rank().isJoker()
                    ? second.color() == first.color()
                    : second.suit() == first.suit();
            if (!follows) {
                throw new IllegalMoveException(second + " cannot follow " + first);
            }
            for (Card card : cards.subList(2, cards.size())) {
                if (card.rank() != second.rank()) {
                    throw new IllegalMoveException(card + " does not have the rank of " + second);
                }
            }
        }
        Card last = cards.getLast();
        if (last.rank() == Rank.ACE && chosenSuit == null) {
            throw new IllegalMoveException("An ace needs a chosen suit");
        }

        for (Card card : cards) {
            hand.remove(card);
            discardPile.add(card);
        }
        activeSuit = last.rank() == Rank.ACE ? chosenSuit : last.suit();

        // A lone 7 always costs a card, even as the player's last one.
        if (last.rank() == Rank.SEVEN) {
            hand.addAll(drawCards(1));
        }

        if (hand.isEmpty()) {
            winner = playerId;
            pendingDraw = 0;
            return;
        }

        if (last.rank().isAttack()) {
            pendingDraw += last.rank().attackValue();
        }
        advanceTurn(last.rank() == Rank.FOUR ? 2 : 1);
    }

    public void play(String playerId, Card card) {
        play(playerId, List.of(card), null);
    }

    /**
     * Draws instead of playing: one card normally, or the whole pending attack. The turn passes.
     *
     * @return the cards drawn, fewer than expected if both piles are exhausted
     */
    public List<Card> draw(String playerId) {
        requireTurn(playerId);
        List<Card> drawn = drawCards(pendingDraw > 0 ? pendingDraw : 1);
        hands.get(playerId).addAll(drawn);
        pendingDraw = 0;
        advanceTurn(1);
        return drawn;
    }

    private List<Card> drawCards(int count) {
        List<Card> drawn = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            if (drawPile.isEmpty()) {
                refillDrawPile();
            }
            if (drawPile.isEmpty()) {
                break;
            }
            drawn.add(drawPile.pop());
        }
        return drawn;
    }

    /** Whether the current player may start a move with this card. */
    public boolean canPlay(Card card) {
        if (pendingDraw > 0 && !card.rank().isAttack()) {
            return false;
        }
        Card top = topCard();
        if (top.rank().isJoker()) {
            return card.rank().isJoker() || card.color() == top.color();
        }
        return card.rank().isJoker() || card.suit() == activeSuit || card.rank() == top.rank();
    }

    public List<String> players() {
        return players;
    }

    public List<Card> hand(String playerId) {
        List<Card> hand = hands.get(playerId);
        if (hand == null) {
            throw new IllegalArgumentException("Unknown player " + playerId);
        }
        return List.copyOf(hand);
    }

    public String currentPlayer() {
        return players.get(currentIndex);
    }

    public Card topCard() {
        return discardPile.getLast();
    }

    /** The suit to follow, empty while a joker is on top: then only its color matters. */
    public Optional<Suit> activeSuit() {
        return Optional.ofNullable(activeSuit);
    }

    /** Cards the current player has to draw unless they answer with an attack card. */
    public int pendingDraw() {
        return pendingDraw;
    }

    public int drawPileSize() {
        return drawPile.size();
    }

    public boolean isFinished() {
        return winner != null;
    }

    public Optional<String> winner() {
        return Optional.ofNullable(winner);
    }

    private void requireTurn(String playerId) {
        if (isFinished()) {
            throw new IllegalMoveException("The game is over");
        }
        if (!hands.containsKey(playerId)) {
            throw new IllegalArgumentException("Unknown player " + playerId);
        }
        if (!currentPlayer().equals(playerId)) {
            throw new IllegalMoveException("It is not " + playerId + "'s turn");
        }
    }

    private static void requireInHand(List<Card> hand, List<Card> cards) {
        List<Card> remaining = new ArrayList<>(hand);
        for (Card card : cards) {
            if (!remaining.remove(card)) {
                throw new IllegalMoveException(card + " is not in the player's hand");
            }
        }
    }

    private void advanceTurn(int steps) {
        currentIndex = (currentIndex + steps) % players.size();
    }

    /** Shuffles the discard pile, except the top card, back into the draw pile. */
    private void refillDrawPile() {
        if (discardPile.size() <= 1) {
            return;
        }
        Card top = discardPile.removeLast();
        Collections.shuffle(discardPile, random);
        drawPile.addAll(discardPile);
        discardPile.clear();
        discardPile.add(top);
    }
}
