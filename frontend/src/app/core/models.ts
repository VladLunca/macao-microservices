export type Suit = 'HEARTS' | 'DIAMONDS' | 'CLUBS' | 'SPADES';

export type Rank =
  | 'TWO'
  | 'THREE'
  | 'FOUR'
  | 'FIVE'
  | 'SIX'
  | 'SEVEN'
  | 'EIGHT'
  | 'NINE'
  | 'TEN'
  | 'JACK'
  | 'QUEEN'
  | 'KING'
  | 'ACE'
  | 'BLACK_JOKER'
  | 'RED_JOKER';

export interface Card {
  rank: Rank;
  suit: Suit | null;
}

export interface PlayMove {
  type: 'PLAY';
  cards: Card[];
  chosenSuit: Suit | null;
}

export interface DrawMove {
  type: 'DRAW';
}

export type Move = PlayMove | DrawMove;

export interface PlayerView {
  playerId: string;
  hand: Card[];
  topCard: Card;
  activeSuit: Suit | null;
  pendingDraw: number;
  opponents: { playerId: string; cardCount: number }[];
  drawPileSize: number;
  currentPlayer: string;
  winner: string | null;
  myTurn: boolean;
}

export interface PlayerInfo {
  playerId: string;
  name: string;
  bot: boolean;
  botControlled: boolean;
}

export interface GameState {
  type: 'STATE';
  view: PlayerView;
  legalMoves: Move[];
  players: PlayerInfo[];
  lastTurn: { playerId: string; move: Move } | null;
}

export interface GameError {
  type: 'ERROR';
  message: string;
}

export type ServerMessage = GameState | GameError;

export interface Seat {
  playerId: string;
  name: string;
  bot: boolean;
}

export interface Room {
  id: string;
  name: string;
  maxPlayers: number;
  hostId: string;
  seats: Seat[];
  status: 'WAITING' | 'STARTED';
  gameId: string | null;
  full: boolean;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: { id: number; username: string };
}
