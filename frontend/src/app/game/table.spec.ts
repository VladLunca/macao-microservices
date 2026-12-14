import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Card, GameState, Move } from '../core/models';
import { Session } from '../core/session';
import { Table } from './table';

class FakeSocket {
  static readonly OPEN = 1;
  static opened: FakeSocket[] = [];

  readonly readyState = FakeSocket.OPEN;
  readonly sent: unknown[] = [];
  onmessage: (event: { data: string }) => void = () => undefined;
  onclose: ((event: { code: number }) => void) | null = null;

  constructor(readonly url: string) {
    FakeSocket.opened.push(this);
  }

  send(data: string): void {
    this.sent.push(JSON.parse(data));
  }

  close(): void {
    this.onclose?.({ code: 1000 });
  }
}

const SEVEN: Card = { rank: 'SEVEN', suit: 'CLUBS' };
const QUEEN: Card = { rank: 'QUEEN', suit: 'CLUBS' };
const ACE: Card = { rank: 'ACE', suit: 'HEARTS' };
const PLAY_BOTH: Move = { type: 'PLAY', cards: [SEVEN, QUEEN], chosenSuit: null };
const ACE_FOR_SPADES: Move = { type: 'PLAY', cards: [ACE], chosenSuit: 'SPADES' };

const MY_TURN: GameState = {
  type: 'STATE',
  view: {
    playerId: '1',
    hand: [ACE, SEVEN, QUEEN],
    topCard: { rank: 'SEVEN', suit: 'HEARTS' },
    activeSuit: 'HEARTS',
    pendingDraw: 0,
    opponents: [{ playerId: '2', cardCount: 5 }],
    drawPileSize: 40,
    currentPlayer: '1',
    winner: null,
    myTurn: true,
  },
  legalMoves: [
    { type: 'PLAY', cards: [SEVEN], chosenSuit: null },
    PLAY_BOTH,
    { type: 'PLAY', cards: [ACE], chosenSuit: 'HEARTS' },
    ACE_FOR_SPADES,
    { type: 'DRAW' },
  ],
  players: [
    { playerId: '1', name: 'ana', bot: false, botControlled: false },
    { playerId: '2', name: 'bob', bot: false, botControlled: true },
  ],
  lastTurn: { playerId: '2', move: { type: 'DRAW' } },
};

describe('Table', () => {
  let fixture: ComponentFixture<Table>;
  let page: HTMLElement;

  beforeEach(async () => {
    vi.useFakeTimers();
    vi.stubGlobal('WebSocket', FakeSocket);
    FakeSocket.opened = [];
    TestBed.configureTestingModule({
      imports: [Table],
      providers: [provideRouter([]), { provide: Session, useValue: { token: () => 'jwt' } }],
    });
    fixture = TestBed.createComponent(Table);
    fixture.componentRef.setInput('gameId', 'g1');
    page = fixture.nativeElement;
    fixture.detectChanges();
    receive(MY_TURN);
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  const socket = () => FakeSocket.opened.at(-1)!;

  function receive(message: unknown): void {
    socket().onmessage({ data: JSON.stringify(message) });
    fixture.detectChanges();
  }

  function button(name: string): HTMLButtonElement {
    const found = [...page.querySelectorAll('button')].find(
      (element) => (element.getAttribute('aria-label') ?? element.textContent?.trim()) === name,
    );
    if (!found) {
      throw new Error(`No button called ${name}`);
    }
    return found;
  }

  function click(name: string): void {
    button(name).click();
    fixture.detectChanges();
  }

  it('connects to the game with the token', () => {
    expect(socket().url).toContain('/ws/game/g1?access_token=jwt');
  });

  it('shows who plays and what happened', () => {
    expect(page.textContent).toContain('Your turn');
    expect(page.textContent).toContain('bob drew from the pile.');
    expect(page.textContent).toContain('Away, a bot is playing');
  });

  it('plays the picked cards in the order they were picked', () => {
    expect(button('Queen of clubs').disabled).toBe(true);

    click('Seven of clubs');
    click('Queen of clubs');
    click('Play 2 cards');

    expect(socket().sent).toEqual([PLAY_BOTH]);
  });

  it('starts a new move with a card that cannot join the picked ones', () => {
    click('Seven of clubs');
    click('Ace of hearts');

    expect(button('Seven of clubs').getAttribute('aria-pressed')).toBe('false');
    expect(button('Ace of hearts').getAttribute('aria-pressed')).toBe('true');
  });

  it('asks for a suit before playing an ace', () => {
    click('Ace of hearts');
    click('spades');

    expect(socket().sent).toEqual([ACE_FOR_SPADES]);
  });

  it('cannot play or draw when it is not my turn', () => {
    receive({
      ...MY_TURN,
      legalMoves: [],
      view: { ...MY_TURN.view, myTurn: false, currentPlayer: '2' },
    });

    expect(page.textContent).toContain('bob is playing');
    expect(button('Draw').disabled).toBe(true);
    expect(button('Seven of clubs').disabled).toBe(true);
  });

  it('shows why a move was refused', () => {
    receive({ type: 'ERROR', message: 'Not your turn' });

    expect(page.querySelector('[role=alert]')?.textContent).toContain('Not your turn');
  });

  it('reconnects when the connection drops', () => {
    socket().onclose!({ code: 1006 });
    fixture.detectChanges();
    expect(page.textContent).toContain('Reconnecting');

    vi.advanceTimersByTime(1000);

    expect(FakeSocket.opened).toHaveLength(2);
  });

  it('does not fight over the game with another tab', () => {
    socket().onclose!({ code: 1000 });
    fixture.detectChanges();
    vi.advanceTimersByTime(60_000);

    expect(page.textContent).toContain('open somewhere else');
    expect(FakeSocket.opened).toHaveLength(1);
  });

  it('gives up on a game that cannot be reached', () => {
    for (let i = 0; i < 10; i++) {
      socket().onclose!({ code: 1006 });
      vi.advanceTimersByTime(10_000);
    }
    fixture.detectChanges();

    expect(page.textContent).toContain('could not be reached');
    expect(FakeSocket.opened).toHaveLength(6);
  });

  it('does not retry a game that refuses the player', () => {
    socket().onclose!({ code: 1002 });
    fixture.detectChanges();
    vi.advanceTimersByTime(60_000);

    expect(page.textContent).toContain('could not be reached');
    expect(FakeSocket.opened).toHaveLength(1);
  });

  it('announces the winner', () => {
    receive({ ...MY_TURN, legalMoves: [], view: { ...MY_TURN.view, myTurn: false, winner: '1' } });

    expect(page.textContent).toContain('You win!');
    expect(page.textContent).toContain('Back to rooms');
  });
});
