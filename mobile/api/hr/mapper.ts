/* Mapper of the people manager answers (docs/contrato/people-manager.md, "Aparelho"). */
import type { HrPerson, ManagerGrant } from '../../types/hr.ts';

export type { HrPerson, ManagerGrant } from '../../types/hr.ts';

/** an item of POST /api/app/persons/list (ManagedEmployeeDTO) */
export interface HrPersonApi {
  id: number | string;
  name: string;
  badge?: string | number | null;
  jobTitle?: string | null;
  payrollCode?: string | number | null;
  hasFace?: boolean;
  hasDescriptor?: boolean;
}

export function hrPersonFromApi(person: HrPersonApi): HrPerson {
  const mapped: HrPerson = {
    id: String(person.id),
    name: person.name,
    hasFace: !!person.hasFace,
    hasDescriptor: !!person.hasDescriptor,
  };
  if (person.badge != null) mapped.badge = person.badge;
  if (person.jobTitle != null) mapped.role = person.jobTitle;
  if (person.payrollCode !== undefined) mapped.payroll = person.payrollCode;
  return mapped;
}

/** POST /api/app/persons/manager answer (ManagerGrantDTO; expiresAt is a local date-time) */
export interface ManagerGrantApi {
  grant: string;
  expiresAt: string;
  name: string;
}

export const managerGrantFromApi = (answer: ManagerGrantApi): ManagerGrant => ({
  grant: answer.grant,
  expiresAt: answer.expiresAt,
  name: answer.name,
});
