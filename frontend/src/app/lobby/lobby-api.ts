import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { Room } from '../core/models';

const ROOMS = '/api/lobby/rooms';

@Injectable({ providedIn: 'root' })
export class LobbyApi {
  private readonly http = inject(HttpClient);

  list(): Observable<Room[]> {
    return this.http.get<Room[]>(ROOMS);
  }

  get(roomId: string): Observable<Room> {
    return this.http.get<Room>(`${ROOMS}/${roomId}`);
  }

  create(name: string, maxPlayers: number): Observable<Room> {
    return this.http.post<Room>(ROOMS, { name, maxPlayers });
  }

  join(roomId: string): Observable<Room> {
    return this.http.post<Room>(`${ROOMS}/${roomId}/join`, null);
  }

  leave(roomId: string): Observable<void> {
    return this.http.post<void>(`${ROOMS}/${roomId}/leave`, null);
  }

  addBot(roomId: string): Observable<Room> {
    return this.http.post<Room>(`${ROOMS}/${roomId}/bots`, null);
  }

  removeBot(roomId: string, botId: string): Observable<Room> {
    return this.http.delete<Room>(`${ROOMS}/${roomId}/bots/${botId}`);
  }

  start(roomId: string): Observable<Room> {
    return this.http.post<Room>(`${ROOMS}/${roomId}/start`, null);
  }
}
