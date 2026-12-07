/* People manager (PE-13): grant by the manager's own face, list of employees and their thumbnails. */
import { deviceRequest, type DeviceSession } from '../session.ts';
import {
  HR_MANAGER_TIMEOUT_MS,
  HR_PEOPLE_TIMEOUT_MS,
  HR_PHOTO_TIMEOUT_MS,
} from '../../constants/timeouts.ts';
import {
  hrPersonFromApi,
  managerGrantFromApi,
  type HrPersonApi,
  type ManagerGrant,
  type ManagerGrantApi,
  type HrPerson,
} from './mapper.ts';
import { listOf } from '../../utils/object.ts';

export type { HrPerson, ManagerGrant } from './mapper.ts';

const routesAPI = {
  manager: '/api/app/persons/manager',
  list: '/api/app/persons/list',
  photo: '/api/app/persons/photo',
};

/** the server checks the face (employee credential) and whether this employee is a people manager */
export async function requestManagerGrant(
  session: DeviceSession,
  pk: string,
): Promise<ManagerGrant> {
  return managerGrantFromApi(
    await deviceRequest<ManagerGrantApi>(session, 'POST', routesAPI.manager, {
      body: { employeeId: Number(pk) },
      pk,
      timeoutMs: HR_MANAGER_TIMEOUT_MS,
    }),
  );
}

export async function fetchHrPeople(session: DeviceSession, grant: string): Promise<HrPerson[]> {
  const answer = await deviceRequest<HrPersonApi[]>(session, 'POST', routesAPI.list, {
    body: { grant },
    timeoutMs: HR_PEOPLE_TIMEOUT_MS,
  });
  return listOf(answer).map(hrPersonFromApi);
}

/** 96 px thumbnail as a data URL (null = no photo) */
export async function fetchHrPhoto(
  session: DeviceSession,
  grant: string,
  pk: string,
): Promise<string | null> {
  const answer = await deviceRequest<{ photo?: string | null }>(session, 'POST', routesAPI.photo, {
    body: { grant, employeeId: Number(pk) },
    timeoutMs: HR_PHOTO_TIMEOUT_MS,
  });
  return answer.photo || null;
}
