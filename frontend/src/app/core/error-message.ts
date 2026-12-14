import { HttpErrorResponse } from '@angular/common/http';

/** The text to show for a failed request: the server's ProblemDetail when there is one. */
export function errorMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    if (typeof error.error?.detail === 'string') {
      return error.error.detail;
    }
    if (error.status === 0 || error.status >= 500) {
      return 'The server is not available right now. Try again in a moment.';
    }
  }
  return 'That did not work. Try again.';
}
