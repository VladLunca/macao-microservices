import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Room } from '../core/models';
import { Session } from '../core/session';
import { RoomPage } from './room-page';

const ROOM: Room = {
  id: 'r1',
  name: 'Friday table',
  maxPlayers: 3,
  hostId: '1',
  seats: [{ playerId: '1', name: 'ana', bot: false }],
  status: 'WAITING',
  gameId: null,
  full: false,
};
const BOT = { playerId: 'bot-1', name: 'Bot 1', bot: true };

describe('RoomPage', () => {
  let fixture: ComponentFixture<RoomPage>;
  let backend: HttpTestingController;
  let page: HTMLElement;

  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  function open(userId: string, room: Room): void {
    TestBed.configureTestingModule({
      imports: [RoomPage],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Session, useValue: { userId: signal(userId) } },
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(RoomPage);
    fixture.componentRef.setInput('roomId', 'r1');
    page = fixture.nativeElement;
    fixture.detectChanges();
    refresh(room);
  }

  function refresh(room: Room): void {
    vi.advanceTimersByTime(2000);
    backend.match('/api/lobby/rooms/r1').forEach((request) => request.flush(room));
    fixture.detectChanges();
  }

  const button = (name: string) =>
    [...page.querySelectorAll('button')].find((element) => element.textContent?.trim() === name);

  it('lets the host start only with two players', () => {
    open('1', ROOM);
    expect(button('Start game')?.disabled).toBe(true);

    button('Add bot')!.click();
    backend.expectOne('/api/lobby/rooms/r1/bots').flush({ ...ROOM, seats: [...ROOM.seats, BOT] });
    fixture.detectChanges();

    expect(page.textContent).toContain('Bot 1');
    expect(button('Start game')?.disabled).toBe(false);
  });

  it('offers a seat to someone who only has the link', () => {
    open('2', ROOM);

    expect(button('Take a seat')).toBeDefined();
    expect(button('Start game')).toBeUndefined();
  });

  it('takes everyone to the game once the host starts it', () => {
    const seats = [...ROOM.seats, { playerId: '2', name: 'bob', bot: false }];
    open('2', { ...ROOM, seats });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    refresh({ ...ROOM, seats, status: 'STARTED', gameId: 'g1' });

    expect(navigate).toHaveBeenCalledWith(['/games', 'g1'], { replaceUrl: true });
  });

  it('says when the room is gone', () => {
    open('1', ROOM);
    vi.advanceTimersByTime(2000);
    backend.expectOne('/api/lobby/rooms/r1').flush(null, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(page.textContent).toContain('This room is closed');
  });
});
