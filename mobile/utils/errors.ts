/* Message of anything thrown, for toasts and on-screen notices. */
export const errorMessage = (error: unknown): string =>
  error instanceof Error ? error.message : String(error);
