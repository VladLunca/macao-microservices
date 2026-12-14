import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, input, OnInit, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { catchError, EMPTY, exhaustMap, Observable, timer } from 'rxjs';
import { errorMessage } from '../core/error-message';
import { Room } from '../core/models';
import { Session } from '../core/session';
import { LobbyApi } from './lobby-api';

const REFRESH_MS = 2000;
const MIN_PLAYERS = 2;

@Component({
  selector: 'app-room-page',
  imports: [RouterLink],
  templateUrl: './room-page.html',
  styleUrl: './room-page.scss',
})
export class RoomPage implements OnInit {
  private readonly api = inject(LobbyApi);
  private readonly router = inject(Router);
  private readonly session = inject(Session);
  private readonly destroyRef = inject(DestroyRef);

  readonly roomId = input.required<string>();

  protected readonly room = signal<Room | null>(null);
  protected readonly gone = signal(false);
  protected readonly loadError = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly isHost = computed(() => this.room()?.hostId === this.session.userId());
  protected readonly isSeated = computed(() =>
    this.room()?.seats.some((seat) => seat.playerId === this.session.userId()),
  );
  protected readonly canStart = computed(() => (this.room()?.seats.length ?? 0) >= MIN_PLAYERS);
  protected readonly emptySeats = computed(() => {
    const room = this.room();
    return room ? Array.from({ length: room.maxPlayers - room.seats.length }, (_, i) => i) : [];
  });

  ngOnInit(): void {
    timer(0, REFRESH_MS)
      .pipe(
        exhaustMap(() => (this.busy() || this.gone() ? EMPTY : this.load())),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((room) => {
        this.loadError.set(null);
        // an action started meanwhile will bring a newer room
        if (!this.busy()) {
          this.show(room);
        }
      });
  }

  protected join(): void {
    this.run(this.api.join(this.roomId()));
  }

  protected addBot(): void {
    this.run(this.api.addBot(this.roomId()));
  }

  protected removeBot(botId: string): void {
    this.run(this.api.removeBot(this.roomId(), botId));
  }

  protected start(): void {
    this.run(this.api.start(this.roomId()));
  }

  protected leave(): void {
    this.busy.set(true);
    this.api.leave(this.roomId()).subscribe({
      next: () => this.router.navigateByUrl('/rooms'),
      error: (error) => this.fail(error),
    });
  }

  private load(): Observable<Room> {
    return this.api.get(this.roomId()).pipe(
      catchError((error: HttpErrorResponse) => {
        if (error.status === 404) {
          this.gone.set(true);
        } else {
          this.loadError.set(errorMessage(error));
        }
        return EMPTY;
      }),
    );
  }

  private run(request: Observable<Room>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (room) => {
        this.busy.set(false);
        this.show(room);
      },
      error: (error) => this.fail(error),
    });
  }

  private fail(error: unknown): void {
    this.error.set(errorMessage(error));
    this.busy.set(false);
  }

  private show(room: Room): void {
    this.room.set(room);
    if (room.gameId && this.isSeated()) {
      this.router.navigate(['/games', room.gameId], { replaceUrl: true });
    }
  }
}
