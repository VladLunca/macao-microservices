import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { Session } from './core/session';

describe('App', () => {
  function render(username: string | null): HTMLElement {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        { provide: Session, useValue: { username: signal(username) } },
      ],
    });
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    return fixture.nativeElement;
  }

  it('shows who is signed in', () => {
    expect(render('ana').querySelector('header')?.textContent).toContain('ana');
  });

  it('has no header before the login', () => {
    expect(render(null).querySelector('header')).toBeNull();
  });
});
