/*
 * Warehouse / PPE mapper (docs/contrato/ppe.md): the only place that knows the API JSON field names and codes.
 * App types are in types/warehouse.ts.
 */
import {
  ListedMovementType,
  MovementStatus,
  MovementType,
  type Bundle,
  type CompleteBody,
  type CompletionAnswer,
  type DashboardTotals,
  type EmployeeRecord,
  type Holding,
  type Inventory,
  type InventoryBody,
  type Material,
  type MaterialInput,
  type MovementBody,
  type MovementSummary,
  type PpePerson,
  type Profile,
  type Reason,
  type SupportData,
  type Warehouse,
} from '../../types/warehouse.ts';
import { optional } from '../../utils/object.ts';

/* ---------- API shapes ---------- */

/** MaterialDTO / OfflineMaterialDTO (the fields the app reads) */
export interface MaterialApi {
  id: number;
  code?: string;
  description: string;
  type?: string;
  caNumber?: string | null;
  caValidUntil?: string | null;
  caExpired?: boolean;
  hasPhoto?: boolean;
  replacementDays?: number | null;
  controlsStock?: boolean;
  stock?: number;
  stockByWarehouse?: Record<string, number>;
  minimumStock?: number | null;
  active?: boolean;
}
/** EmployeeSummaryDTO / EmployeeDTO / OfflinePersonDTO */
export interface PpePersonApi {
  personId: number;
  name: string;
  badge?: string | number | null;
  jobTitle?: string | null;
  jobTitleId?: number | null;
  company?: string | null;
  hasFace?: boolean;
}
/** PossessionDTO (employee file) / OfflinePossessionDTO (bundle, with personId) */
export interface HoldingApi {
  personId?: number;
  materialId: number;
  description?: string;
  caNumber?: string | null;
  balance: number;
  lastDelivery?: string | null;
  nextReplacement?: string | null;
}
/** ProfileItemDTO (employee file) / OfflineProfileDTO (bundle, with jobTitleId) */
export interface ProfileApi {
  jobTitleId?: number;
  materialId: number;
  quantity: number;
  replacementDays?: number | null;
}
export interface WarehouseApi {
  code: string;
  description: string;
  active?: boolean;
}
export interface ReasonApi {
  id: number;
  code?: string;
  description: string;
  type: number;
  returnsToStock?: boolean;
  active?: boolean;
}
/** SupportDTO / OfflineSupportDTO */
export interface SupportApi {
  warehouses?: WarehouseApi[];
  reasons?: ReasonApi[];
}
/** MovementSummaryDTO / OfflinePendingDTO */
export interface MovementSummaryApi {
  id: number | string;
  code?: string;
  type?: string;
  status?: string;
  personId?: number;
  name?: string;
  badge?: string | number | null;
  warehouse?: string | null;
  createdAt?: string;
  createdBy?: string;
  completedAt?: string | null;
  faceSimilarity?: number | null;
  faceChecked?: boolean | null;
  items?: string;
}
/** OfflinePackageDTO */
export interface BundleApi {
  generatedAt?: string;
  materials?: MaterialApi[];
  people?: PpePersonApi[];
  profiles?: ProfileApi[];
  possession?: HoldingApi[];
  pending?: MovementSummaryApi[];
  stock?: { warehouse: string; materialId: number; quantity: number }[];
  support?: SupportApi;
}
/** InventoryScreenDTO */
export interface InventoryApi {
  warehouse: string;
  items?: {
    id: number;
    code?: string;
    description: string;
    caNumber?: string | null;
    quantity: number;
  }[];
}
/** EmployeeFileDTO */
export interface EmployeeRecordApi {
  employee: PpePersonApi;
  profile?: ProfileApi[];
  possession?: HoldingApi[];
}
/** MovementCompletedDTO */
export interface CompletionApi {
  faceSimilarity?: number | null;
  faceChecked?: boolean | null;
  duplicate?: boolean;
  message?: string;
}
/** PanelDTO.totals (PanelTotalsDTO) */
export interface PanelTotalsApi {
  pending?: number;
  replacementOverdue?: number;
  replacementSoon?: number;
  caExpired?: number;
  caExpiring?: number;
  possessionCaExpired?: number;
  lowStock?: number;
  inCirculation?: number;
  stock?: number;
}

/* ---------- enums ---------- */

const MOVEMENT_TYPE_CODE: Record<ListedMovementType, string> = {
  [ListedMovementType.Delivery]: 'DELIVERY',
  [ListedMovementType.Return]: 'RETURN',
  [ListedMovementType.Disposal]: 'DISPOSAL',
  [ListedMovementType.Transport]: 'TRANSFER',
};

export const movementTypeToApi = (type: MovementType): string => MOVEMENT_TYPE_CODE[type];

/** server code -> app value (unknown codes pass through) */
export function movementTypeFromApi(
  code: string | undefined,
): ListedMovementType | string | undefined {
  const found = (Object.keys(MOVEMENT_TYPE_CODE) as ListedMovementType[]).find(
    (type) => MOVEMENT_TYPE_CODE[type] === code,
  );
  return found ?? code;
}

/** movement status codes of the API */
export const MovementStatusCode = {
  Pending: 'PENDING',
  InTransit: 'IN_TRANSIT',
  Completed: 'COMPLETED',
  Cancelled: 'CANCELLED',
} as const;

const MOVEMENT_STATUS_FROM_API: Record<string, MovementStatus> = {
  [MovementStatusCode.Pending]: MovementStatus.Pending,
  [MovementStatusCode.InTransit]: MovementStatus.InTransit,
  [MovementStatusCode.Completed]: MovementStatus.Completed,
  [MovementStatusCode.Cancelled]: MovementStatus.Cancelled,
};

/** API status -> app value (unknown codes pass through) */
export const movementStatusFromApi = (
  code: string | undefined,
): MovementStatus | string | undefined =>
  code === undefined ? undefined : (MOVEMENT_STATUS_FROM_API[code] ?? code);

/** confirmation by password (any other mode = face) */
const PASSWORD_MODE = 'password';

/* ---------- API -> app ---------- */

export const materialFromApi = (item: MaterialApi): Material => ({
  id: item.id,
  code: item.code,
  description: item.description,
  kind: item.type,
  ca: item.caNumber,
  caExpiresAt: item.caValidUntil,
  caExpired: item.caExpired,
  hasPhoto: item.hasPhoto,
  exchangeDays: item.replacementDays,
  tracksStock: item.controlsStock,
  stock: item.stock,
  stockByWarehouse: item.stockByWarehouse,
  minimumStock: item.minimumStock,
  active: item.active,
});

export const personFromApi = (item: PpePersonApi): PpePerson => ({
  pk: item.personId,
  name: item.name,
  badge: optional(item.badge),
  role: optional(item.jobTitle),
  roleId: item.jobTitleId,
  company: optional(item.company),
  hasFace: item.hasFace,
});

export const holdingFromApi = (item: HoldingApi): Holding => ({
  personId: item.personId,
  materialId: item.materialId,
  description: item.description,
  ca: item.caNumber,
  balance: item.balance,
  lastDeliveryAt: item.lastDelivery,
  nextExchangeAt: item.nextReplacement,
});

export const profileFromApi = (item: ProfileApi): Profile => ({
  roleId: item.jobTitleId,
  materialId: item.materialId,
  quantity: item.quantity,
  exchangeDays: item.replacementDays,
});

export const warehouseFromApi = (item: WarehouseApi): Warehouse => ({
  code: item.code,
  description: item.description,
  active: item.active,
});

export const reasonFromApi = (item: ReasonApi): Reason => ({
  id: item.id,
  code: item.code,
  description: item.description,
  type: item.type,
  returnsToStock: item.returnsToStock,
  active: item.active,
});

export const supportFromApi = (item: SupportApi | null | undefined): SupportData => ({
  warehouses: (item?.warehouses ?? []).map(warehouseFromApi),
  reasons: (item?.reasons ?? []).map(reasonFromApi),
});

export const movementSummaryFromApi = (item: MovementSummaryApi): MovementSummary => ({
  id: item.id,
  code: item.code,
  type: movementTypeFromApi(item.type),
  status: movementStatusFromApi(item.status),
  personId: item.personId,
  name: item.name,
  badge: optional(item.badge),
  warehouse: item.warehouse,
  createdAt: item.createdAt,
  createdBy: item.createdBy,
  completedAt: item.completedAt,
  similarity: item.faceSimilarity,
  faceChecked: item.faceChecked,
  items: item.items,
});

export const bundleFromApi = (item: BundleApi): Bundle => ({
  generatedAt: item.generatedAt,
  materials: (item.materials ?? []).map(materialFromApi),
  people: (item.people ?? []).map(personFromApi),
  profiles: (item.profiles ?? []).map(profileFromApi),
  holdings: (item.possession ?? []).map(holdingFromApi),
  pending: (item.pending ?? []).map(movementSummaryFromApi),
  stock: (item.stock ?? []).map((entry) => ({
    warehouse: entry.warehouse,
    materialId: entry.materialId,
    quantity: entry.quantity,
  })),
  support: supportFromApi(item.support),
});

export const inventoryFromApi = (item: InventoryApi): Inventory => ({
  warehouse: item.warehouse,
  items: (item.items ?? []).map((row) => ({
    id: row.id,
    code: row.code,
    description: row.description,
    ca: row.caNumber,
    quantity: row.quantity,
  })),
});

export const employeeRecordFromApi = (item: EmployeeRecordApi): EmployeeRecord => ({
  employee: personFromApi(item.employee),
  profiles: (item.profile ?? []).map(profileFromApi),
  holdings: (item.possession ?? []).map(holdingFromApi),
});

export const completionFromApi = (item: CompletionApi): CompletionAnswer => ({
  similarity: item.faceSimilarity,
  checked: item.faceChecked ?? undefined,
  message: item.message,
});

export function dashboardFromApi(totals: PanelTotalsApi | null | undefined): DashboardTotals {
  const source = totals ?? {};
  return {
    pending: source.pending,
    overdueExchanges: source.replacementOverdue,
    upcomingExchanges: source.replacementSoon,
    expiredCa: source.caExpired,
    expiringCa: source.caExpiring,
    inUseWithExpiredCa: source.possessionCaExpired,
    lowStock: source.lowStock,
    inCirculation: source.inCirculation,
    inStock: source.stock,
  };
}

/* ---------- app -> API ---------- */

/** MovementBody -> MovementCreateDTO */
export const movementBodyToApi = (body: MovementBody): Record<string, unknown> => ({
  type: movementTypeToApi(body.type),
  personId: body.personId,
  warehouse: body.warehouse,
  items: body.items.map((item) => ({
    materialId: item.materialId,
    quantity: item.quantity,
    ...(item.reasonId != null ? { reasonId: item.reasonId } : {}),
  })),
  // queued items saved before this field existed have none: false (a disposal from the stock)
  fromEmployee: body.fromEmployee === true,
});

/** CompleteBody -> MovementCompleteDTO */
export function completeBodyToApi(body: CompleteBody): Record<string, unknown> {
  const out: Record<string, unknown> = { signature: body.signature };
  if (body.photo !== undefined) out.photo = body.photo;
  if (body.descriptor !== undefined) out.faceDescriptor = body.descriptor;
  if (body.itemPhoto !== undefined) out.itemPhoto = body.itemPhoto;
  if (body.warehouse !== undefined) out.warehouse = body.warehouse;
  if (body.mode !== undefined) out.mode = PASSWORD_MODE;
  if (body.password !== undefined) out.password = body.password;
  if (body.passwordCheckedOffline !== undefined)
    out.passwordCheckedOffline = body.passwordCheckedOffline;
  return out;
}

/** InventoryBody -> InventoryCountDTO */
export const inventoryBodyToApi = (body: InventoryBody): Record<string, unknown> => ({
  warehouse: body.warehouse,
  items: body.items.map((item) => ({ materialId: item.materialId, counted: item.counted })),
  notes: body.note,
});

/** MaterialInput -> MaterialSaveDTO */
export const materialInputToApi = (input: MaterialInput): Record<string, unknown> => ({
  code: input.code,
  description: input.description,
  type: input.kind,
  caNumber: input.ca,
  replacementDays: input.exchangeDays,
  minimumStock: input.minimumStock,
  controlsStock: input.tracksStock,
  active: input.active,
  ...(input.manualCa ? { caManual: true } : {}),
});

/** offline metadata of a queued operation -> offlineId (the server ignores repeats) and happenedAt */
export const offlineToApi = (meta?: { offlineId: string; happenedAt?: string }) =>
  meta
    ? { offlineId: meta.offlineId, ...(meta.happenedAt ? { happenedAt: meta.happenedAt } : {}) }
    : {};

/** movements report query: from/to days and the movement type code */
export const reportQueryToApi = (from: string, until: string, type: MovementType) =>
  `from=${from}&to=${until}&type=${movementTypeToApi(type)}`;
