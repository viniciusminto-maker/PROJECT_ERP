/* Calls of the time clock screen: HR messages and the count of documents waiting for the employee's signature. */
import { deviceRequest, query, type DeviceSession } from '../session.ts';
import { TIME_CLOCK_LOOKUP_TIMEOUT_MS } from '../../constants/timeouts.ts';
import { hrMessageFromApi, type HrMessage, type HrMessageApi } from './mapper.ts';
import { listOf } from '../../utils/object.ts';

export type { HrMessage } from './mapper.ts';

const routesAPI = {
  messages: '/api/app/messages',
  messageRead: (id: number) => `/api/app/messages/${id}/read`,
  documents: '/api/app/documents',
};

export async function fetchHrMessages(session: DeviceSession, pk: string): Promise<HrMessage[]> {
  const answer = await deviceRequest<HrMessageApi[]>(
    session,
    'GET',
    routesAPI.messages + query({ personId: pk }),
    { pk, timeoutMs: TIME_CLOCK_LOOKUP_TIMEOUT_MS },
  );
  return listOf(answer).map(hrMessageFromApi);
}

export async function markHrMessageRead(
  session: DeviceSession,
  messageId: number,
  pk: string,
): Promise<void> {
  // 204 without body; the credential still goes for the employee
  await deviceRequest(session, 'POST', routesAPI.messageRead(messageId), { pk });
}

export async function fetchPendingDocumentsCount(
  session: DeviceSession,
  pk: string,
): Promise<number> {
  const answer = await deviceRequest<{ pendingCount?: number }>(
    session,
    'GET',
    routesAPI.documents + query({ personId: pk }),
    { pk, timeoutMs: TIME_CLOCK_LOOKUP_TIMEOUT_MS },
  );
  return Number(answer.pendingCount) || 0;
}
