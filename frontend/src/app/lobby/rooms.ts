import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { catchError, EMPTY, exhaustMap, Observable, timer } from 'rxjs';
import { errorMessage } from '../core/error-message';
import { Room } from '../core/models';
import { Session } from '../core/session';
import { LobbyApi } from './lobby-api';

const REFRESH_MS = 3000;

@Component({
  selector: 'app-rooms',
  imports: [ReactiveFormsModule],
  templateUrl: './rooms.html',
  styleUrl: './rooms.scss',
})
export class Rooms {
  private readonly api = inject(LobbyApi);
  private readonly router = inject(Router);
  private readonly session = inject(Session);

  protected readonly sizes = [2, 3, 4, 5, 6];
  protected readonly rooms = signal<Room[] | null>(null);
  protected readonly loadError = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: [`${this.session.username()}'s table`, [Validators.required, Validators.maxLength(30)]],
    maxPlayers: [4],
  });

  constructor() {
    timer(0, REFRESH_MS)
      .pipe(
        exhaustMap(() =>
          this.api.list().pipe(
            catchError((error) => {
              this.loadError.set(errorMessage(error));
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((rooms) => {
        this.rooms.set(rooms);
        this.loadError.set(null);
      });
  }

  protected isMine(room: Room): boolean {
    return room.seats.some((seat) => seat.playerId === this.session.userId());
  }

  protected create(): void {
    if (this.form.valid) {
      const { name, maxPlayers } = this.form.getRawValue();
      this.enter(this.api.create(name.trim(), Number(maxPlayers)));
    }
  }

  protected open(room: Room): void {
    if (this.isMine(room)) {
      this.router.navigate(['/rooms', room.id]);
    } else {
      this.enter(this.api.join(room.id));
    }
  }

  private enter(request: Observable<Room>): void {
    this.busy.set(true);
    this.actionError.set(null);
    request.subscribe({
      next: (room) => this.router.navigate(['/rooms', room.id]),
      error: (error) => {
        this.actionError.set(errorMessage(error));
        this.busy.set(false);
      },
    });
  }
}
