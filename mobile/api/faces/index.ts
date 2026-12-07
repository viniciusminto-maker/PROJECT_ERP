/* Faces of the device: full download, registration by the people manager (direct or queued), removal and samples. */
import { ApiErrorCode, errorCodeOf } from '../request.ts';
import { deviceRequest, type DeviceSession } from '../session.ts';
import { FACES_DOWNLOAD_TIMEOUT_MS, UPLOAD_TIMEOUT_MS } from '../../constants/timeouts.ts';
import type { Descriptor, FaceLocal } from '../../types/face.ts';
import { listOf } from '../../utils/object.ts';
import {
  faceRegistrationToApi,
  toLocalFace,
  type FaceRegistration,
  type FaceSync,
} from './mapper.ts';

export {
  employmentFromApi,
  toLocalFace,
  type FaceLinkApi,
  type FaceRegistration,
  type FaceSync,
} from './mapper.ts';

const routesAPI = {
  download: '/api/sync/faces',
  registration: '/api/sync/faces/registration',
  remove: '/api/sync/faces/remove',
  sample: '/api/sync/faces/sample',
};

/** every registration of the device's companies (no photo, no CPF); only the ones with a descriptor */
export async function downloadFaces(session: DeviceSession): Promise<FaceLocal[]> {
  const answer = await deviceRequest<FaceSync[]>(session, 'GET', routesAPI.download, {
    timeoutMs: FACES_DOWNLOAD_TIMEOUT_MS,
  });
  return listOf(answer)
    .map(toLocalFace)
    .filter((face) => face.descriptors.length > 0);
}

/** throws RequestError: 409 = face too similar to another person; code GRANT_INVALID = grant expired */
export async function registerFace(
  session: DeviceSession,
  registration: FaceRegistration,
): Promise<void> {
  await deviceRequest(session, 'POST', routesAPI.registration, {
    body: faceRegistrationToApi(registration),
    timeoutMs: UPLOAD_TIMEOUT_MS,
  });
}

/** the grant expired or is no longer valid (the photo waits for a new one) */
export const isGrantError = (data: Record<string, unknown>): boolean =>
  errorCodeOf(data) === ApiErrorCode.GrantInvalid;

export async function removeFace(session: DeviceSession, grant: string, pk: string): Promise<void> {
  await deviceRequest(session, 'POST', routesAPI.remove, {
    body: { grant, employeeId: Number(pk) },
  });
}

/** a very safe reading kept as a new sample of the person's registration */
export async function sendFaceSample(
  session: DeviceSession,
  pk: string,
  descriptor: Descriptor,
): Promise<void> {
  await deviceRequest(session, 'POST', routesAPI.sample, {
    body: { employeeId: Number(pk), descriptor },
  });
}
