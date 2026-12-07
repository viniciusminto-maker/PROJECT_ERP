/*
 * Warehouse / PPE calls (docs/contrato/ppe.md):
 *   manager (face recognized + materials manager): Device token on /api/app/ppe/manager/* with ?managerId= on every
 *   route;
 *   portal online: Bearer (panel login) on /api/ppe/*;
 *   portal offline: Device token + "X-Almox" (30-day credential issued on the last online login).
 */
import { AuthKind, request, ResponseType, type HttpMethod, type RequestAuth } from '../request.ts';
import {
  SESSION_REQUEST_TIMEOUT_MS,
  SIGNATURE_TIMEOUT_MS,
  WAREHOUSE_BUNDLE_TIMEOUT_MS,
} from '../../constants/timeouts.ts';
import {
  MovementType,
  WarehouseAccessType,
  type Bundle,
  type CompleteBody,
  type CompletionAnswer,
  type DashboardTotals,
  type EmployeeRecord,
  type Inventory,
  type InventoryBody,
  type Material,
  type MaterialInput,
  type MovementBody,
  type MovementSummary,
  type PpePerson,
  type SupportData,
  type WarehouseContext,
} from '../../types/warehouse.ts';
import {
  MovementStatusCode,
  bundleFromApi,
  completeBodyToApi,
  completionFromApi,
  dashboardFromApi,
  employeeRecordFromApi,
  inventoryBodyToApi,
  inventoryFromApi,
  materialFromApi,
  materialInputToApi,
  movementBodyToApi,
  movementSummaryFromApi,
  offlineToApi,
  personFromApi,
  reportQueryToApi,
  supportFromApi,
  type BundleApi,
  type CompletionApi,
  type EmployeeRecordApi,
  type InventoryApi,
  type MaterialApi,
  type MovementSummaryApi,
  type PanelTotalsApi,
  type PpePersonApi,
  type SupportApi,
} from './mapper.ts';
import { listOf } from '../../utils/object.ts';

const routesAPI = {
  credential: '/api/app/warehouse/credential',
  movements: '/api/ppe/movements',
  pendingMovements: `/api/ppe/movements?status=${MovementStatusCode.Pending}`,
  completeMovement: (id: number) => `/api/ppe/movements/${id}/complete`,
  cancelMovement: (id: number) => `/api/ppe/movements/${id}/cancel`,
  movementTerm: (id: number) => `/api/ppe/movements/${id}/term`,
  employees: '/api/ppe/employees',
  employee: (pk: number) => `/api/ppe/employees/${pk}`,
  materials: '/api/ppe/materials',
  material: (id: number) => `/api/ppe/materials/${id}`,
  materialPhoto: (id: number) => `/api/ppe/materials/${id}/photo`,
  support: '/api/ppe/support',
  inventory: '/api/ppe/inventory',
  offline: '/api/ppe/offline',
  panel: '/api/ppe/panel',
  /* manager side (device token) */
  managerPending: '/api/app/ppe/manager/pending',
  managerMovements: '/api/app/ppe/manager/movements',
  managerOffline: '/api/app/ppe/manager/offline',
  managerPrefix: '/api/app/ppe/manager/',
  managerPhotoPrefix: '/api/app/ppe/photo/',
  portalPrefix: '/api/ppe/',
};

const PORTAL_PHOTO = /^\/api\/ppe\/materials\/\d+\/photo$/;
const PENDING_FILTER = new RegExp(`(^|&)status=${MovementStatusCode.Pending}(&|$)`);

/** portal path (/api/ppe/...) -> manager path (/api/app/ppe/manager/...) with ?managerId= (any method) */
export function managerRoute(path: string, pk: string, method: HttpMethod): string {
  const [pathOnly = '', queryString = ''] = path.split('?');
  let route: string;
  if (pathOnly === routesAPI.movements && PENDING_FILTER.test(queryString) && method === 'GET')
    route = routesAPI.managerPending;
  else if (pathOnly === routesAPI.movements && method === 'GET') route = routesAPI.managerMovements;
  else if (PORTAL_PHOTO.test(pathOnly) && method === 'GET')
    return pathOnly
      .replace(routesAPI.materials + '/', routesAPI.managerPhotoPrefix)
      .replace(/\/photo$/, '');
  else if (pathOnly === routesAPI.offline) route = routesAPI.managerOffline;
  else route = pathOnly.replace(/^\/api\/ppe\//, routesAPI.managerPrefix);
  const params = new URLSearchParams(queryString);
  params.set('managerId', pk);
  const search = params.toString();
  return search ? `${route}?${search}` : route;
}

function authFor(context: WarehouseContext): RequestAuth {
  const access = context.access;
  if (access.type === WarehouseAccessType.Manager)
    return { kind: AuthKind.Device, token: context.deviceToken };
  if (access.token) return { kind: AuthKind.Bearer, token: access.token };
  return {
    kind: AuthKind.Warehouse,
    deviceToken: context.deviceToken,
    credential: access.credential,
  };
}

/** one warehouse call; an OK answer that is not JSON (tunnel down) counts as no network */
function warehouseRequest<T>(
  context: WarehouseContext,
  method: HttpMethod,
  path: string,
  body?: Record<string, unknown>,
  timeoutMs = SESSION_REQUEST_TIMEOUT_MS,
): Promise<T> {
  const access = context.access;
  const isManager = access.type === WarehouseAccessType.Manager;
  return request<T>({
    base: context.base,
    path: isManager ? managerRoute(path, access.pk, method) : path,
    method,
    body,
    timeoutMs,
    nonJsonIsNetwork: true,
    auth: authFor(context),
  });
}

/** 30-day credential ("X-Almox") that lets this device use the warehouse offline */
export interface WarehouseCredential {
  credential: string;
  /** ISO date-time */
  expiresAt: string;
}

export async function fetchWarehouseCredential(
  base: string,
  sessionToken: string,
  deviceToken: string,
): Promise<WarehouseCredential> {
  const answer = await request<{ credential: string; expiresAt: string }>({
    base,
    path: routesAPI.credential,
    method: 'POST',
    body: { deviceToken },
    timeoutMs: SESSION_REQUEST_TIMEOUT_MS,
    auth: { kind: AuthKind.Bearer, token: sessionToken },
  });
  return { credential: answer.credential, expiresAt: answer.expiresAt };
}

export async function fetchBundle(context: WarehouseContext): Promise<Bundle> {
  return bundleFromApi(
    await warehouseRequest<BundleApi>(
      context,
      'GET',
      routesAPI.offline,
      undefined,
      WAREHOUSE_BUNDLE_TIMEOUT_MS,
    ),
  );
}

/** pending deliveries (other movement types are not delivered from this list) */
export async function fetchPendingMovements(context: WarehouseContext): Promise<MovementSummary[]> {
  const answer = await warehouseRequest<MovementSummaryApi[]>(
    context,
    'GET',
    routesAPI.pendingMovements,
  );
  return listOf(answer)
    .map(movementSummaryFromApi)
    .filter((movement) => !movement.type || movement.type === MovementType.Delivery);
}

export async function fetchMovementsReport(
  context: WarehouseContext,
  from: string,
  until: string,
  type: MovementType,
): Promise<MovementSummary[]> {
  const answer = await warehouseRequest<MovementSummaryApi[]>(
    context,
    'GET',
    `${routesAPI.movements}?${reportQueryToApi(from, until, type)}`,
  );
  return listOf(answer).map(movementSummaryFromApi);
}

export async function searchEmployees(
  context: WarehouseContext,
  search: string,
): Promise<PpePerson[]> {
  const answer = await warehouseRequest<PpePersonApi[]>(
    context,
    'GET',
    `${routesAPI.employees}?q=${encodeURIComponent(search)}`,
  );
  return listOf(answer).map(personFromApi);
}

export async function fetchEmployee(
  context: WarehouseContext,
  pk: number,
): Promise<EmployeeRecord> {
  return employeeRecordFromApi(
    await warehouseRequest<EmployeeRecordApi>(context, 'GET', routesAPI.employee(pk)),
  );
}

export async function fetchMaterials(context: WarehouseContext): Promise<Material[]> {
  const answer = await warehouseRequest<MaterialApi[]>(context, 'GET', routesAPI.materials);
  return listOf(answer).map(materialFromApi);
}

export async function saveMaterial(
  context: WarehouseContext,
  id: number | undefined,
  input: MaterialInput,
): Promise<void> {
  await warehouseRequest(
    context,
    id ? 'PUT' : 'POST',
    id ? routesAPI.material(id) : routesAPI.materials,
    materialInputToApi(input),
  );
}

export async function saveMaterialPhoto(
  context: WarehouseContext,
  id: number,
  jpegBase64: string,
): Promise<void> {
  await warehouseRequest(context, 'POST', routesAPI.materialPhoto(id), {
    dataUrl: 'data:image/jpeg;base64,' + jpegBase64,
    camera: true,
  });
}

export async function fetchSupport(context: WarehouseContext): Promise<SupportData> {
  return supportFromApi(await warehouseRequest<SupportApi>(context, 'GET', routesAPI.support));
}

export async function fetchInventory(
  context: WarehouseContext,
  warehouse: string,
): Promise<Inventory> {
  return inventoryFromApi(
    await warehouseRequest<InventoryApi>(
      context,
      'GET',
      `${routesAPI.inventory}?warehouse=${encodeURIComponent(warehouse)}`,
    ),
  );
}

export async function fetchDashboard(context: WarehouseContext): Promise<DashboardTotals> {
  const answer = await warehouseRequest<{ totals?: PanelTotalsApi | null }>(
    context,
    'GET',
    routesAPI.panel,
  );
  return dashboardFromApi(answer.totals);
}

/** offline metadata sent with queued operations: offlineId (the server ignores repeats) and when it happened */
export interface OfflineMeta {
  offlineId: string;
  happenedAt?: string;
}

export async function createMovement(
  context: WarehouseContext,
  body: MovementBody,
  meta?: OfflineMeta,
): Promise<number> {
  // 201; a repeated offlineId answers 200 with duplicate: true and the same id
  const answer = await warehouseRequest<{ id: number; duplicate?: boolean; message?: string }>(
    context,
    'POST',
    routesAPI.movements,
    {
      ...movementBodyToApi(body),
      ...offlineToApi(meta),
    },
  );
  return answer.id;
}

export async function completeMovement(
  context: WarehouseContext,
  id: number,
  body: CompleteBody,
  meta?: OfflineMeta,
): Promise<CompletionAnswer> {
  return completionFromApi(
    await warehouseRequest<CompletionApi>(
      context,
      'POST',
      routesAPI.completeMovement(id),
      { ...completeBodyToApi(body), ...offlineToApi(meta) },
      SIGNATURE_TIMEOUT_MS,
    ),
  );
}

export async function cancelMovement(
  context: WarehouseContext,
  id: number,
  reason: string,
): Promise<void> {
  await warehouseRequest(context, 'POST', routesAPI.cancelMovement(id), { reason });
}

/** returns the server message */
export async function saveInventoryCount(
  context: WarehouseContext,
  body: InventoryBody,
  meta?: OfflineMeta,
): Promise<string | undefined> {
  const answer = await warehouseRequest<{ message?: string }>(
    context,
    'POST',
    routesAPI.inventory,
    { ...inventoryBodyToApi(body), ...offlineToApi(meta) },
  );
  return answer.message;
}

/** term PDF of a completed movement, as base64 */
export function fetchMovementTerm(context: WarehouseContext, id: number): Promise<string> {
  const access = context.access;
  const path = routesAPI.movementTerm(id);
  return request<string>({
    base: context.base,
    path: access.type === WarehouseAccessType.Manager ? managerRoute(path, access.pk, 'GET') : path,
    timeoutMs: null,
    responseType: ResponseType.Base64,
    auth: authFor(context),
  });
}
