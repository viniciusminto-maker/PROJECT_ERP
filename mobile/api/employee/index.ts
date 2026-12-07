/* The employee in front of the device: credential after the face matches, and lookup by CPF. */
import { deviceRequest, type DeviceSession } from '../session.ts';
import type { Descriptor, Employment, EmployeeCredential } from '../../types/face.ts';

const routesAPI = {
  credential: '/api/app/credential',
  cpf: '/api/app/cpf',
};

/** POST /api/app/credential answer (CredentialDTO, expiresAt in ms) */
export interface CredentialApi {
  credential: string;
  expiresAt: number;
  employeeIds: (string | number)[];
}

export const credentialFromApi = (answer: CredentialApi): EmployeeCredential => ({
  token: answer.credential,
  expiresAt: Number(answer.expiresAt) || 0,
  pks: (answer.employeeIds ?? []).map(String),
});

/** CredentialRequestDTO: the employment recognized, the person's other employments and the face read now */
export const credentialRequestToApi = (pks: number[], descriptor: Descriptor) => ({
  employeeId: pks[0],
  linkedEmployeeIds: pks.slice(1),
  faceDescriptor: descriptor,
});

/** the server checks the descriptor again and issues the short employee credential for all the person's employments */
export async function requestCredential(
  session: DeviceSession,
  pks: number[],
  descriptor: Descriptor,
): Promise<EmployeeCredential> {
  return credentialFromApi(
    await deviceRequest<CredentialApi>(session, 'POST', routesAPI.credential, {
      body: credentialRequestToApi(pks, descriptor),
    }),
  );
}

/** one active employment of the CPF (CpfPersonLinkDTO) */
export interface CpfLinkApi {
  id: number | string;
  payrollCode?: string | null;
  badge?: string | number | null;
  company?: string | null;
  jobTitle?: string | null;
  cnpj?: string | null;
  linkNumber?: string | null;
}

/** POST /api/app/cpf answer (CpfPersonDTO) */
export interface CpfPersonApi {
  key?: string;
  name: string;
  cpfHash?: string;
  links?: CpfLinkApi[];
}

export interface CpfPerson {
  /** grouping key of the person (same as the faces "group"), when the server has one */
  key?: string;
  name: string;
  employments: Employment[];
}

export function cpfEmploymentFromApi(link: CpfLinkApi): Employment {
  const employment: Employment = { pk: String(link.id) };
  if (link.payrollCode !== undefined) employment.payroll = link.payrollCode;
  if (link.badge !== undefined) employment.badge = link.badge;
  if (link.company !== undefined) employment.company = link.company;
  if (link.linkNumber !== undefined) employment.number = link.linkNumber;
  if (link.cnpj !== undefined) employment.cnpj = link.cnpj;
  if (link.jobTitle !== undefined) employment.role = link.jobTitle;
  return employment;
}

export const cpfPersonFromApi = (person: CpfPersonApi): CpfPerson => ({
  key: person.key,
  name: person.name,
  employments: (person.links ?? []).map(cpfEmploymentFromApi),
});

/** active employments of a CPF (null = no person in the answer); no active employment = 404 with the message */
export async function findByCpf(session: DeviceSession, cpf: string): Promise<CpfPerson | null> {
  const answer = await deviceRequest<CpfPersonApi | null>(session, 'POST', routesAPI.cpf, {
    body: { cpf },
  });
  return answer && answer.name ? cpfPersonFromApi(answer) : null;
}
