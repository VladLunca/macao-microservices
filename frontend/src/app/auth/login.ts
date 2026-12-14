import { Component, computed, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { errorMessage } from '../core/error-message';
import { Session } from '../core/session';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class Login {
  private readonly session = inject(Session);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  readonly returnUrl = input<string>();

  protected readonly registering = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly action = computed(() => (this.registering() ? 'Create account' : 'Log in'));

  protected readonly loginForm = this.fb.group({
    login: ['', Validators.required],
    password: ['', Validators.required],
  });

  protected readonly registerForm = this.fb.group({
    username: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9_]{3,20}$/)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });

  protected toggle(): void {
    this.registering.update((registering) => !registering);
    this.error.set(null);
  }

  protected submit(): void {
    const form = this.registering() ? this.registerForm : this.loginForm;
    if (form.invalid) {
      form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set(null);

    const { username, email, password } = this.registerForm.getRawValue();
    const credentials = this.loginForm.getRawValue();
    const request = this.registering()
      ? this.session.register(username, email, password)
      : this.session.login(credentials.login, credentials.password);

    request.subscribe({
      next: () => this.router.navigateByUrl(this.returnUrl() ?? '/rooms'),
      error: (error) => {
        this.error.set(errorMessage(error));
        this.busy.set(false);
      },
    });
  }

  protected invalid(field: 'username' | 'email' | 'password'): boolean {
    const control = this.registerForm.controls[field];
    return control.touched && control.invalid;
  }
}
