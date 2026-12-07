/* People manager types of the app (the API mapper api/hr/mapper.ts converts the server answers into these). */

/** an active employee in the people manager list */
export interface HrPerson {
  /** employment pk */
  id: string;
  name: string;
  badge?: string | number;
  role?: string;
  payroll?: string | number | null;
  /** a photo is stored in the registration */
  hasFace: boolean;
  /** the recognition has the face (descriptors) */
  hasDescriptor: boolean;
}

export interface ManagerGrant {
  grant: string;
  /** ISO date-time */
  expiresAt: string;
  /** manager name */
  name: string;
}
