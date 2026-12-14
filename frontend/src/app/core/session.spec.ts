import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { Session } from './session';

describe('Session', () => {
  let session: Session;
  let backend: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    session = TestBed.inject(Session);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  function login(expiresIn = 3600): void {
    session.login('ana', 'parola123').subscribe();
    backend.expectOne('/api/auth/login').flush({
      accessToken: 'jwt',
      tokenType: 'Bearer',
      expiresIn,
      user: { id: 7, username: 'ana' },
    });
  }

  it('keeps the user after a login', () => {
    login();

    expect(session.token()).toBe('jwt');
    expect(session.userId()).toBe('7');
    expect(session.username()).toBe('ana');
  });

  it('has no token once it expired', () => {
    login(-1);

    expect(session.token()).toBeNull();
  });

  it('sends the token with API requests', () => {
    login();

    TestBed.inject(HttpClient).get('/api/lobby/rooms').subscribe();

    const request = backend.expectOne('/api/lobby/rooms').request;
    expect(request.headers.get('Authorization')).toBe('Bearer jwt');
  });

  it('asks for a new login when the server rejects the token', () => {
    login();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    TestBed.inject(HttpClient)
      .get('/api/lobby/rooms')
      .subscribe({ error: () => undefined });
    backend.expectOne('/api/lobby/rooms').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(session.token()).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], expect.anything());
  });

  it('leaves a wrong password to the login page', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate');

    session.login('ana', 'wrong').subscribe({ error: () => undefined });
    backend.expectOne('/api/auth/login').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(navigate).not.toHaveBeenCalled();
  });
});
