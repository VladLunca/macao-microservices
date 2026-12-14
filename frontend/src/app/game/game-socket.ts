import { inject, Injectable, OnDestroy, signal } from '@angular/core';
import { GameState, Move, ServerMessage } from '../core/models';
import { Session } from '../core/session';

export type ConnectionStatus = 'connecting' | 'open' | 'reconnecting' | 'replaced' | 'unavailable';

const NORMAL_CLOSURE = 1000;
/** The gateway accepts every connection and closes it like this when game-service refuses it. */
const REFUSED = 1002;
const MAX_DELAY_MS = 8000;
const MAX_FAILED_ATTEMPTS = 6;

/** The connection to one game. Provided by the table, so it lives as long as the page. */
@Injectable()
export class GameSocket implements OnDestroy {
  private readonly session = inject(Session);

  readonly state = signal<GameState | null>(null);
  readonly error = signal<string | null>(null);
  readonly status = signal<ConnectionStatus>('connecting');

  private gameId = '';
  private socket: WebSocket | null = null;
  private retry: ReturnType<typeof setTimeout> | undefined;
  private failedAttempts = 0;

  connect(gameId: string): void {
    this.gameId = gameId;
    this.open();
  }

  send(move: Move): void {
    if (this.socket?.readyState === WebSocket.OPEN) {
      this.error.set(null);
      this.socket.send(JSON.stringify(move));
    }
  }

  ngOnDestroy(): void {
    clearTimeout(this.retry);
    if (this.socket) {
      this.socket.onclose = null;
      this.socket.close();
    }
  }

  private open(): void {
    const token = this.session.token();
    if (!token) {
      this.status.set('unavailable');
      return;
    }
    const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
    const socket = new WebSocket(
      `${scheme}://${location.host}/ws/game/${this.gameId}?access_token=${encodeURIComponent(token)}`,
    );
    this.socket = socket;
    socket.onmessage = (event) => this.receive(JSON.parse(event.data));
    socket.onclose = (event) => this.closed(event);
  }

  private receive(message: ServerMessage): void {
    if (message.type === 'STATE') {
      this.failedAttempts = 0;
      this.status.set('open');
      this.state.set(message);
      this.error.set(null);
    } else {
      this.error.set(message.message);
    }
  }

  private closed(event: CloseEvent): void {
    if (this.state()?.view.winner) {
      return;
    }
    if (event.code === NORMAL_CLOSURE) {
      this.status.set('replaced');
      return;
    }
    if (event.code === REFUSED || ++this.failedAttempts >= MAX_FAILED_ATTEMPTS) {
      this.status.set('unavailable');
      return;
    }
    this.status.set(this.state() ? 'reconnecting' : 'connecting');
    const delay = Math.min(1000 * 2 ** (this.failedAttempts - 1), MAX_DELAY_MS);
    this.retry = setTimeout(() => this.open(), delay);
  }
}
