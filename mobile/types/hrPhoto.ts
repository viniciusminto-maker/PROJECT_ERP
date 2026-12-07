/* Face photo taken by HR without internet: it goes to the server later with the HR user's grant. */

/** why the server refused it (grant expired, face too similar to another person, anything else) */
export const HrPhotoError = { Grant: 'grant', Similar: 'similar', Other: 'other' } as const;
export type HrPhotoError = (typeof HrPhotoError)[keyof typeof HrPhotoError];

export interface PendingHrPhoto {
  pk: string;
  name: string;
  imageBase64: string;
  descriptors: number[][];
  grant: string;
  /** name of the people manager who took it */
  manager: string;
  /** ISO date-time */
  takenAt: string;
  /** confirmed by the manager even though it looks like another person */
  force?: boolean;
  error?: HrPhotoError;
  message?: string;
}
