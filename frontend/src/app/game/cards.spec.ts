import { Card, Move } from '../core/models';
import { canStartWith, cardName, exactPlays, sortHand } from './cards';

const SEVEN: Card = { rank: 'SEVEN', suit: 'CLUBS' };
const QUEEN: Card = { rank: 'QUEEN', suit: 'CLUBS' };
const ACE: Card = { rank: 'ACE', suit: 'CLUBS' };
const JOKER: Card = { rank: 'RED_JOKER', suit: null };

const MOVES: Move[] = [
  { type: 'PLAY', cards: [SEVEN], chosenSuit: null },
  { type: 'PLAY', cards: [SEVEN, QUEEN], chosenSuit: null },
  { type: 'PLAY', cards: [ACE], chosenSuit: 'HEARTS' },
  { type: 'PLAY', cards: [ACE], chosenSuit: 'SPADES' },
  { type: 'DRAW' },
];

describe('cards', () => {
  it('lets a card be picked only when a legal move starts that way', () => {
    expect(canStartWith(MOVES, [SEVEN])).toBe(true);
    expect(canStartWith(MOVES, [SEVEN, QUEEN])).toBe(true);
    expect(canStartWith(MOVES, [QUEEN])).toBe(false);
    expect(canStartWith(MOVES, [QUEEN, SEVEN])).toBe(false);
  });

  it('finds the plays made of exactly the picked cards', () => {
    expect(exactPlays(MOVES, [SEVEN])).toEqual([MOVES[0]]);
    expect(exactPlays(MOVES, [])).toEqual([]);
  });

  it('offers one play per suit for an ace', () => {
    expect(exactPlays(MOVES, [ACE]).map((move) => move.chosenSuit)).toEqual(['HEARTS', 'SPADES']);
  });

  it('sorts the hand by suit and rank, jokers last, without changing it', () => {
    const hand = [JOKER, QUEEN, SEVEN];

    expect(sortHand(hand)).toEqual([SEVEN, QUEEN, JOKER]);
    expect(hand[0]).toBe(JOKER);
  });

  it('names cards', () => {
    expect(cardName(QUEEN)).toBe('Queen of clubs');
    expect(cardName(JOKER)).toBe('Red joker');
  });
});
