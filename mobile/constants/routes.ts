/* Values of Expo Router params shared between the screen that navigates and the screen that reads them. */

/** `reason` param of the pairing screen */
export const PairingReason = { Disconnected: 'disconnected' } as const;
export type PairingReason = (typeof PairingReason)[keyof typeof PairingReason];

/** `origin` param of "Meus EPIs": where the inactivity timeout returns to */
export const PpeOrigin = { PpeMenu: 'ppeMenu' } as const;
export type PpeOrigin = (typeof PpeOrigin)[keyof typeof PpeOrigin];
