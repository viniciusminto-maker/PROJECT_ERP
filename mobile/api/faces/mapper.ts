/*
 * Mapper between the face JSON of the API (contract docs/contrato/clocking.md, persons.md, people-manager.md) and the
 * app types. Only this file knows those field names.
 */
import { normalize, readDescriptors } from '../../utils/descriptor.ts';
import type { Descriptor, Employment, FaceLocal } from '../../types/face.ts';

/** one link (employment) of a face in GET /api/sync/faces (SyncFaceDTO.Link) */
export interface FaceLinkApi {
  employeeId: number | string;
  payrollCode?: string | null;
  badge?: string | number | null;
  company?: string | null;
  jobTitle?: string | null;
  cnpj?: string | null;
  link?: string | null;
  nr1?: boolean;
}

/** one item of GET /api/sync/faces (SyncFaceDTO: one per registration; people with more than one link share "group") */
export interface FaceSync {
  employeeId: number | string;
  name: string;
  badge?: string | number | null;
  payrollCode?: string | null;
  company?: string | null;
  group?: string | null;
  /** stored descriptors, JSON text */
  descriptor?: unknown;
  baseSamples?: number | null;
  links?: FaceLinkApi[] | null;
  nr1?: boolean;
}

export function employmentFromApi(item: FaceLinkApi): Employment {
  const employment: Employment = { pk: String(item.employeeId) };
  if (item.payrollCode !== undefined) employment.payroll = item.payrollCode;
  if (item.badge !== undefined) employment.badge = item.badge;
  if (item.company !== undefined) employment.company = item.company;
  if (item.link !== undefined) employment.number = item.link;
  if (item.nr1 !== undefined) employment.nr1 = item.nr1;
  if (item.cnpj !== undefined) employment.cnpj = item.cnpj;
  if (item.jobTitle !== undefined) employment.role = item.jobTitle;
  return employment;
}

/** GET /api/sync/faces item -> registration stored on the device */
export function toLocalFace(item: FaceSync): FaceLocal {
  const descriptors = readDescriptors(item.descriptor);
  const pk = String(item.employeeId);
  const employments: Employment[] =
    Array.isArray(item.links) && item.links.length
      ? item.links.map(employmentFromApi)
      : [
          {
            pk,
            payroll: item.payrollCode ?? null,
            badge: item.badge ?? null,
            company: item.company ?? null,
            nr1: item.nr1 === true,
          },
        ];
  return {
    pk,
    name: item.name,
    group: item.group ?? null,
    employments,
    descriptors: descriptors.map(normalize),
    baseCount: Math.max(1, Math.min(descriptors.length, Number(item.baseSamples) || 1)),
  };
}

/** a face registered by the people manager / HR (FaceRegistrationDTO) */
export interface FaceRegistration {
  /** people manager grant */
  grant: string;
  pk: string;
  imageBase64: string;
  descriptors: Descriptor[];
  /** saves even if the face looks like another person (the manager confirmed) */
  force: boolean;
  /** ISO date-time the photo was taken */
  takenAt: string;
}

export const faceRegistrationToApi = (registration: FaceRegistration) => ({
  personId: Number(registration.pk),
  grant: registration.grant,
  imageBase64: registration.imageBase64,
  descriptors: registration.descriptors,
  force: registration.force,
  doneAt: registration.takenAt,
});
