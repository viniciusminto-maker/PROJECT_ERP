/* The paired device, as stored in the Keychain/Keystore. */

/** how the device is used: one person's phone or a shared kiosk */
export const Mode = { Personal: 'personal', Kiosk: 'kiosk' } as const;
export type Mode = (typeof Mode)[keyof typeof Mode];

export interface Device {
  /** server address (https) */
  base: string;
  /** device token ("dvc_...") */
  token: string;
  mode: Mode;
}
