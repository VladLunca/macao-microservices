import { Card, Move, PlayMove, Rank, Suit } from '../core/models';

export const SUITS: Suit[] = ['SPADES', 'HEARTS', 'CLUBS', 'DIAMONDS'];

const SUIT_SYMBOLS: Record<Suit, string> = {
  SPADES: '♠',
  HEARTS: '♥',
  CLUBS: '♣',
  DIAMONDS: '♦',
};

const RANK_SYMBOLS: Record<Rank, string> = {
  TWO: '2',
  THREE: '3',
  FOUR: '4',
  FIVE: '5',
  SIX: '6',
  SEVEN: '7',
  EIGHT: '8',
  NINE: '9',
  TEN: '10',
  JACK: 'J',
  QUEEN: 'Q',
  KING: 'K',
  ACE: 'A',
  BLACK_JOKER: 'Joker',
  RED_JOKER: 'Joker',
};

const RANK_ORDER = Object.keys(RANK_SYMBOLS) as Rank[];

export const suitSymbol = (suit: Suit) => SUIT_SYMBOLS[suit];
export const rankSymbol = (rank: Rank) => RANK_SYMBOLS[rank];

export const isRedSuit = (suit: Suit) => suit === 'HEARTS' || suit === 'DIAMONDS';
export const isRed = (card: Card) => (card.suit ? isRedSuit(card.suit) : card.rank === 'RED_JOKER');

export const sameCard = (a: Card, b: Card) => a.rank === b.rank && a.suit === b.suit;

/** The name read out loud or used in a sentence, such as "Queen of hearts". */
export function cardName(card: Card): string {
  const words = card.rank.toLowerCase().replace('_', ' ');
  const name = card.suit ? `${words} of ${card.suit.toLowerCase()}` : words;
  return name[0].toUpperCase() + name.slice(1);
}

export function cardLabel(card: Card): string {
  return card.suit
    ? rankSymbol(card.rank) + suitSymbol(card.suit)
    : isRed(card)
      ? 'red joker'
      : 'black joker';
}

export function sortHand(hand: Card[]): Card[] {
  const suitIndex = (card: Card) => (card.suit ? SUITS.indexOf(card.suit) : SUITS.length);
  return [...hand].sort(
    (a, b) =>
      suitIndex(a) - suitIndex(b) || RANK_ORDER.indexOf(a.rank) - RANK_ORDER.indexOf(b.rank),
  );
}

/** Legal plays that begin with the given cards, in that order. */
function playsStartingWith(moves: Move[], cards: Card[]): PlayMove[] {
  return moves.filter(
    (move): move is PlayMove =>
      move.type === 'PLAY' &&
      move.cards.length >= cards.length &&
      cards.every((card, i) => sameCard(card, move.cards[i])),
  );
}

export const canStartWith = (moves: Move[], cards: Card[]) =>
  playsStartingWith(moves, cards).length > 0;

/** Legal plays made of exactly these cards: one, or one per suit when they end in an ace. */
export function exactPlays(moves: Move[], cards: Card[]): PlayMove[] {
  return cards.length === 0
    ? []
    : playsStartingWith(moves, cards).filter((move) => move.cards.length === cards.length);
}
