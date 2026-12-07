/* Faces as the app keeps them (stored on the device and used by the recognition). */

/** face descriptor: 128 numbers */
export type Descriptor = number[];

/** one employment (vínculo) of a person */
export interface Employment {
  pk: string;
  payroll?: string | number | null;
  badge?: string | number | null;
  company?: string | number | null;
  /** employment number shown as "Vínculo N" */
  number?: string | null;
  /** NR-1 enabled for this employment's company */
  nr1?: boolean;
  cnpj?: string | null;
  role?: string | null;
}

/** one registration stored on the device (descriptors already normalized) */
export interface FaceLocal {
  pk: string;
  name: string;
  /** people with more than one employment share the group */
  group: string | null;
  employments: Employment[];
  descriptors: Descriptor[];
  /** how many of the first descriptors come from the registration (fixed); the rest is learned with use */
  baseCount: number;
}

/** a person as the recognition sees it: employments of the same group become ONE person */
export interface Person {
  key: string;
  name: string;
  descriptors: Descriptor[];
  base: Descriptor[];
  employments: Employment[];
}

/** the person recognized right now and the employment in use */
export interface Employee {
  person: Person;
  employment: Employment;
  recognizedAt: number;
}

/** short-lived credential the server issues when the face matches (header "X-Colaborador") */
export interface EmployeeCredential {
  /** employments (pk) it covers */
  pks: string[];
  token: string;
  /** expiry, ms */
  expiresAt: number;
}
