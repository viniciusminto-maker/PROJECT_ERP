/* My timesheet (calculation of a period, PDF) and the requests to HR. Every call needs the employee credential. */
import { deviceRequest, query, type DeviceSession } from '../session.ts';
import { PDF_TIMEOUT_MS, TIMESHEET_TIMEOUT_MS } from '../../constants/timeouts.ts';
import {
  hrRequestFromApi,
  newHrRequestToApi,
  timesheetFromApi,
  type HrRequest,
  type HrRequestApi,
  type NewHrRequest,
  type TimesheetApi,
  type TimesheetData,
} from './mapper.ts';
import { listOf } from '../../utils/object.ts';

export * from './mapper.ts';

const routesAPI = {
  calculation: '/api/app/timeCalculation',
  pdf: '/api/app/timeCalculation/pdf',
  requests: '/api/app/solicitations',
  cancelRequest: (id: number) => `/api/app/solicitations/${id}/cancel`,
};

/** calculation of a period: 0 = current (open), 1.. = closed periods from the history */
export async function fetchTimesheet(
  session: DeviceSession,
  pk: string,
  periodIndex: number,
): Promise<TimesheetData> {
  return timesheetFromApi(
    await deviceRequest<TimesheetApi>(
      session,
      'GET',
      routesAPI.calculation + query({ employeeId: pk, index: periodIndex }),
      { pk, timeoutMs: TIMESHEET_TIMEOUT_MS },
    ),
  );
}

export interface ServerPdf {
  base64: string;
  name: string;
}

export async function fetchTimesheetPdf(
  session: DeviceSession,
  pk: string,
  periodIndex: number,
): Promise<ServerPdf> {
  const answer = await deviceRequest<{ pdfBase64: string; fileName: string }>(
    session,
    'GET',
    routesAPI.pdf + query({ employeeId: pk, index: periodIndex }),
    { pk, timeoutMs: PDF_TIMEOUT_MS },
  );
  return { base64: answer.pdfBase64, name: answer.fileName };
}

export async function fetchHrRequests(session: DeviceSession, pk: string): Promise<HrRequest[]> {
  const answer = await deviceRequest<HrRequestApi[]>(
    session,
    'GET',
    routesAPI.requests + query({ employeeId: pk }),
    { pk },
  );
  return listOf(answer).map(hrRequestFromApi);
}

/** returns the server message, if any */
export async function createHrRequest(
  session: DeviceSession,
  request: NewHrRequest,
): Promise<string | undefined> {
  const answer = await deviceRequest<{ id?: number; message?: string }>(
    session,
    'POST',
    routesAPI.requests,
    { body: newHrRequestToApi(request), pk: request.pk },
  );
  return answer.message;
}

/** returns the server message, if any */
export async function cancelHrRequest(
  session: DeviceSession,
  pk: string,
  id: number,
): Promise<string | undefined> {
  const answer = await deviceRequest<{ message?: string }>(
    session,
    'POST',
    routesAPI.cancelRequest(id),
    { body: { employeeId: Number(pk) }, pk },
  );
  return answer.message;
}
