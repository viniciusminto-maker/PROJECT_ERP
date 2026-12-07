/* Every key of the local `meta` table, in one place. */

/** password verifier scopes (offline password check) */
export const VerifierScope = { Admin: 'admin', Hr: 'hr', Warehouse: 'warehouse' } as const;
export type VerifierScope = (typeof VerifierScope)[keyof typeof VerifierScope];

export const MetaKey = {
  /** when faces were last downloaded (ms) */
  facesSyncedAt: 'facesSyncedAt',
  /** server clock offset (Clock) */
  clock: 'clock',
  companyName: 'companyName',
  /** tenant of the paired device */
  tenant: 'tenant',
  /** device name in the panel */
  deviceName: 'deviceName',
  /** HR list of people (manager session cache) */
  hrPeople: 'hr:people',
  /** prefix of the HR photos waiting to be sent (one per pk) */
  hrPendingPhotoPrefix: 'hr:pendingPhoto:',
  password: (scope: VerifierScope, login: string) =>
    `password:${scope}:${login.trim().toLowerCase()}`,
  hrMessages: (pk: string) => 'hrMessages:' + pk,
  pendingDocuments: (pk: string) => 'pendingDocuments:' + pk,
  hrPendingPhoto: (pk: string) => 'hr:pendingPhoto:' + pk,
  hrManager: (pk: string) => 'hr:manager:' + pk,
  timesheet: (pk: string, periodIndex: number) => `timesheet:${pk}:${periodIndex}`,
  /** my PPE screen cache (CachedValue<MyPpe>) */
  ppeMine: (pk: string) => 'ppe:mine:' + pk,
  /** PPE term PDF opened once with internet */
  ppeTerm: (id: number) => 'ppe:term:' + id,
  /** warehouse operations waiting to be sent (QueueItem[]) */
  ppeQueue: 'ppe:queue',
  /** last operations refused by the server (QueueFailure[]) */
  ppeFailures: 'ppe:failures',
  /** offline bundle of the materials manager */
  ppeManagerBundle: 'ppe:bundle:manager',
  /** offline bundle of a portal user */
  ppeUserBundle: (login: string) => 'ppe:bundle:user:' + login.toLowerCase(),
} as const;

/** cached API answer with the time it was saved */
export interface CachedValue<T> {
  value: T;
  /** missing only in copies migrated from very old versions */
  savedAt?: number;
}
