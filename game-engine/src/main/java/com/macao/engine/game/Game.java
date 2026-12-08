package com.macao.engine.game;

import com.macao.engine.card.Card;
import com.macao.engine.card.Deck;
import com.macao.engine.card.RandomShuffler;
import com.macao.engine.card.Rank;
import com.macao.engine.card.Shuffler;
import com.macao.engine.card.Suit;
import com.macao.engine.move.Move;
import com.macao.engine.view.PlayerView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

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
 *   <li>Several cards of the same rank can be played together; the last one sets the suit.
 *       Every attack card counts, but any number of 4s skips only the next player.</li>
 *   <li>4 makes  the next player skip their turn.</li>
 *   <li>7, or a group of 7s, lets the player add, in the same move, one card of the last 7's suit,
 *       optionally followed by the other cards of that rank in any suit (e.g. 7 of clubs, queen of
 *       clubs, queen of hearts). Instead of that card, the joker of the 7's color can follow it.
 *       A move ending in a 7 makes the player draw one card, even if it was their last card.</li>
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
    private final Shuffler shuffler;

    private int currentIndex;
    private Suit activeSuit;
    private int pendingDraw;
    private String winner;

    private Game(List<String> players, Shuffler shuffler) {
        this.players = List.copyOf(players);
        this.shuffler = shuffler;
    }

    public static Game start(List<String> playerIds) {
        return start(playerIds, new Random());
    }

    public static Game start(List<String> playerIds, Random random) {
        return start(playerIds, new RandomShuffler(random));
    }

    public static Game start(List<String> playerIds, Shuffler shuffler) {
        if (playerIds.size() < MIN_PLAYERS || playerIds.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "A game needs " + MIN_PLAYERS + "-" + MAX_PLAYERS + " players, got " + playerIds.size());
        }
        if (playerIds.stream().distinct().count() != playerIds.size()) {
            throw new IllegalArgumentException("Player ids must be unique");
        }

        Game game = new Game(playerIds, shuffler);
        game.drawPile.addAll(shuffler.shuffle(Deck.standard()));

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

    static Game of(Map<String, List<Card>> hands, Card topCard, List<Card> drawPile) {
        Game game = new Game(new ArrayList<>(hands.keySet()), new RandomShuffler(new Random(0)));
        hands.forEach((player, hand) -> game.hands.put(player, new ArrayList<>(hand)));
        game.discardPile.add(topCard);
        game.activeSuit = topCard.suit();
        game.drawPile.addAll(drawPile);
        return game;
    }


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
        int groupSize = 1;
        while (groupSize < cards.size() && cards.get(groupSize).rank() == first.rank()) {
            groupSize++;
        }
        if (groupSize < cards.size()) {
            Card lastOfGroup = cards.get(groupSize - 1);
            Card follower = cards.get(groupSize);
            if (first.rank() != Rank.SEVEN) {
                throw new IllegalMoveException(follower + " does not have the rank of " + first);
            }
            if (!canFollowSeven(lastOfGroup, follower)) {
                throw new IllegalMoveException(follower + " cannot follow " + lastOfGroup);
            }
            for (Card card : cards.subList(groupSize + 1, cards.size())) {
                if (card.rank() != follower.rank()) {
                    throw new IllegalMoveException(card + " does not have the rank of " + follower);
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

        pendingDraw += cards.stream().mapToInt(card -> card.rank().attackValue()).sum();
        advanceTurn(last.rank() == Rank.FOUR ? 2 : 1);
    }

    public void play(String playerId, Card card) {
        play(playerId, List.of(card), null);
    }

    public void apply(String playerId, Move move) {
        switch (move) {
            case Move.Play play -> play(playerId, play.cards(), play.chosenSuit());
            case Move.Draw draw -> draw(playerId);
        }
    }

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

    public List<Move> legalMoves(String playerId) {
        if (!hands.containsKey(playerId)) {
            throw new IllegalArgumentException("Unknown player " + playerId);
        }
        if (isFinished() || !currentPlayer().equals(playerId)) {
            return List.of();
        }
        List<Card> hand = hands.get(playerId);
        Set<Move> moves = new LinkedHashSet<>();

        for (Card first : hand) {
            if (canPlay(first)) {
                addChains(moves, List.of(first), without(hand, first));
            }
        }
        moves.add(new Move.Draw());
        return List.copyOf(moves);
    }

    private static void addChains(Set<Move> moves, List<Card> chain, List<Card> rest) {
        addPlays(moves, chain);
        Card first = chain.getFirst();
        Card last = chain.getLast();
        boolean afterSevens = last.rank() == Rank.SEVEN && first.rank() == Rank.SEVEN;
        for (Card next : rest) {
            if (next.rank() == last.rank() || afterSevens && canFollowSeven(last, next)) {
                List<Card> longer = new ArrayList<>(chain);
                longer.add(next);
                addChains(moves, longer, without(rest, next));
            }
        }
    }

    private static void addPlays(Set<Move> moves, List<Card> cards) {
        if (cards.getLast().rank() == Rank.ACE) {
            for (Suit suit : Suit.values()) {
                moves.add(new Move.Play(cards, suit));
            }
        } else {
            moves.add(new Move.Play(cards, null));
        }
    }

    private static boolean canFollowSeven(Card seven, Card card) {
        return card.rank().isJoker()
                ? card.color() == seven.color()
                : card.suit() == seven.suit();
    }

    private static List<Card> without(List<Card> cards, Card card) {
        List<Card> copy = new ArrayList<>(cards);
        copy.remove(card);
        return copy;
    }

    public PlayerView viewFor(String playerId) {
        List<Card> hand = hand(playerId);
        int me = players.indexOf(playerId);
        List<PlayerView.Opponent> opponents = new ArrayList<>();
        for (int i = 1; i < players.size(); i++) {
            String other = players.get((me + i) % players.size());
            opponents.add(new PlayerView.Opponent(other, hands.get(other).size()));
        }
        return new PlayerView(playerId, hand, topCard(), activeSuit, pendingDraw, opponents,
                drawPile.size(), currentPlayer(), winner);
    }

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

    public Optional<Suit> activeSuit() {
        return Optional.ofNullable(activeSuit);
    }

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

    private void refillDrawPile() {
        if (discardPile.size() <= 1) {
            return;
        }
        Card top = discardPile.removeLast();
        drawPile.addAll(shuffler.shuffle(discardPile));
        discardPile.clear();
        discardPile.add(top);
    }
}
