import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AuthResponse } from './models';

interface StoredSession {
  token: string;
  expiresAt: number;
  userId: string;
  username: string;
}

const KEY = 'macao.session';

@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);
  private readonly stored = signal<StoredSession | null>(read());

  readonly userId = computed(() => this.stored()?.userId ?? null);
  readonly username = computed(() => this.stored()?.username ?? null);

  /** The access token, or null once it has expired. */
  token(): string | null {
    const session = this.stored();
    return session && session.expiresAt > Date.now() ? session.token : null;
  }

  login(login: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/auth/login', { login, password })
      .pipe(tap((response) => this.store(response)));
  }

  register(username: string, email: string, password: string): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>('/api/auth/register', { username, email, password })
      .pipe(tap((response) => this.store(response)));
  }

  clear(): void {
    sessionStorage.removeItem(KEY);
    this.stored.set(null);
  }

  private store(response: AuthResponse): void {
    const session: StoredSession = {
      token: response.accessToken,
      expiresAt: Date.now() + response.expiresIn * 1000,
      userId: String(response.user.id),
      username: response.user.username,
    };
    sessionStorage.setItem(KEY, JSON.stringify(session));
    this.stored.set(session);
  }
}

function read(): StoredSession | null {
  try {
    return JSON.parse(sessionStorage.getItem(KEY) ?? 'null');
  } catch {
    return null;
  }
}
