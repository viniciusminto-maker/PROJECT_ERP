/* Answer of a panel sign-in (warehouse portal), shared by the hook that signs in and the login form. */

export const SignInResult = { Ok: 'ok', Mfa: 'mfa' } as const;
export type SignInResult = (typeof SignInResult)[keyof typeof SignInResult];
