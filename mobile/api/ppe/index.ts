/*
 * My PPE (employee side, device token + employee credential): what is with me, my deliveries/returns and the PDF of
 * the term (docs/contrato/ppe.md, "App do colaborador"). The warehouse (manager/portal) stack lives in services/ppe.
 */
import { deviceRequest, query, type DeviceSession } from '../session.ts';
import { SIGNATURE_TIMEOUT_MS } from '../../constants/timeouts.ts';
import type { ListedMovementType, MovementStatus } from '../../types/warehouse.ts';
import { movementStatusFromApi, movementTypeFromApi } from '../warehouse/mapper.ts';

const routesAPI = {
  mine: '/api/app/ppe',
  term: (id: number) => `/api/app/ppe/term/${id}`,
};

export interface MyPpeHolding {
  materialId: number;
  description: string;
  ca?: string | null;
  balance: number;
  lastDeliveryAt?: string | null;
  /** YYYY-MM-DD */
  nextReplacementAt?: string | null;
}

export interface MyPpeMovement {
  id: number;
  code?: string;
  /** ListedMovementType (unknown codes pass through; empty = delivery) */
  type: ListedMovementType | string;
  /** MovementStatus (unknown codes pass through) */
  status: MovementStatus | string;
  createdAt?: string;
  completedAt?: string | null;
  /** items as text ("2x BOTINA, ...") */
  items?: string;
}

export interface MyPpe {
  employee: { pk: number; name: string; role?: string };
  /** the employee is a materials manager (can open the warehouse) */
  isManager: boolean;
  holdings: MyPpeHolding[];
  movements: MyPpeMovement[];
}

/** GET /api/app/ppe (AppHomeDTO; only the fields the app reads) */
export interface MyPpeApi {
  employee: { personId: number; name: string; jobTitle?: string | null };
  manager: boolean;
  possession?: {
    materialId: number;
    description: string;
    caNumber?: string | null;
    balance: number;
    lastDelivery?: string | null;
    nextReplacement?: string | null;
  }[];
  requests?: {
    id: number;
    code?: string;
    /** DELIVERY, RETURN, TRANSFER, DISPOSAL */
    type: string;
    /** PENDING, IN_TRANSIT, COMPLETED, CANCELLED */
    status: string;
    createdAt?: string;
    completedAt?: string | null;
    items?: string;
  }[];
}

export const myPpeFromApi = (answer: MyPpeApi): MyPpe => ({
  employee: {
    pk: answer.employee?.personId,
    name: answer.employee?.name,
    role: answer.employee?.jobTitle ?? undefined,
  },
  isManager: answer.manager === true,
  holdings: (answer.possession ?? []).map((holding) => ({
    materialId: holding.materialId,
    description: holding.description,
    ca: holding.caNumber,
    balance: holding.balance,
    lastDeliveryAt: holding.lastDelivery,
    nextReplacementAt: holding.nextReplacement,
  })),
  movements: (answer.requests ?? []).map((movement) => ({
    id: movement.id,
    code: movement.code,
    type: movement.type ? (movementTypeFromApi(movement.type) ?? '') : '',
    status: movementStatusFromApi(movement.status) ?? '',
    createdAt: movement.createdAt,
    completedAt: movement.completedAt,
    items: movement.items,
  })),
});

export async function fetchMyPpe(session: DeviceSession, pk: string): Promise<MyPpe> {
  return myPpeFromApi(
    await deviceRequest<MyPpeApi>(session, 'GET', routesAPI.mine + query({ personId: pk }), {
      pk,
    }),
  );
}

export interface PpeTerm {
  name: string;
  pdfBase64: string;
  code?: string;
}

export async function fetchPpeTerm(
  session: DeviceSession,
  pk: string,
  id: number,
): Promise<PpeTerm> {
  const answer = await deviceRequest<{
    code?: string;
    type?: string;
    fileName: string;
    pdfBase64: string;
  }>(session, 'GET', routesAPI.term(id) + query({ personId: pk }), {
    pk,
    timeoutMs: SIGNATURE_TIMEOUT_MS,
  });
  return { name: answer.fileName, pdfBase64: answer.pdfBase64, code: answer.code };
}
