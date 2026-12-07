/* Warehouse / PPE app types (English). Only api/warehouse/mapper.ts knows the API JSON field names. */

/** movement kinds; the API codes are DELIVERY / RETURN / DISPOSAL (see the mapper) */
export const MovementType = {
  Delivery: 'delivery',
  Return: 'return',
  Disposal: 'disposal',
} as const;
export type MovementType = (typeof MovementType)[keyof typeof MovementType];

/** kinds a listed movement can have: the ones the app creates plus the transport between warehouses (TRANSFER) */
export const ListedMovementType = { ...MovementType, Transport: 'transport' } as const;
export type ListedMovementType = (typeof ListedMovementType)[keyof typeof ListedMovementType];

/**
 * movement status, shared by the warehouse and "Meus EPIs"; the mapper converts the API codes (PENDING, IN_TRANSIT,
 * COMPLETED, CANCELLED) and the screen text lives in utils/warehouse.ts (MOVEMENT_STATUS_LABEL)
 */
export const MovementStatus = {
  Pending: 'pending',
  InTransit: 'inTransit',
  Completed: 'completed',
  Cancelled: 'cancelled',
} as const;
export type MovementStatus = (typeof MovementStatus)[keyof typeof MovementStatus];

/** reason kinds of the support data (`Reason.type`) */
export const ReasonType = {
  Return: 1,
  Disposal: 3,
} as const;

export const WarehouseAccessType = {
  /** materials manager recognized by the face: device token + /api/app/ppe/manager/* */
  Manager: 'manager',
  /** site user: panel session online, warehouse credential ("X-Almox") offline */
  Portal: 'portal',
} as const;

export type WarehouseAccess =
  | { type: typeof WarehouseAccessType.Manager; pk: string; name: string }
  | {
      type: typeof WarehouseAccessType.Portal;
      login: string;
      token: string | null;
      credential: string | null;
    };

/** device + access used by every warehouse call */
export interface WarehouseContext {
  base: string;
  deviceToken: string;
  access: WarehouseAccess;
}

export interface Material {
  id: number;
  code?: string;
  description: string;
  /** EPI, UNIFORME, FERRAMENTA, MATERIAL (server codes, shown as is) */
  kind?: string;
  ca?: string | null;
  caExpiresAt?: string | null;
  caExpired?: boolean;
  hasPhoto?: boolean;
  exchangeDays?: number | null;
  tracksStock?: boolean;
  stock?: number;
  stockByWarehouse?: Record<string, number>;
  minimumStock?: number | null;
  active?: boolean;
}

export interface PpePerson {
  pk: number;
  name: string;
  badge?: string | number;
  role?: string;
  roleId?: number | null;
  company?: string;
  hasFace?: boolean;
}

export interface Holding {
  personId?: number;
  materialId: number;
  description?: string;
  ca?: string | null;
  balance: number;
  lastDeliveryAt?: string | null;
  nextExchangeAt?: string | null;
}

export interface Profile {
  roleId?: number;
  materialId: number;
  quantity: number;
  exchangeDays?: number | null;
}

export interface Warehouse {
  code: string;
  description: string;
  active?: boolean;
}

export interface Reason {
  id: number;
  code?: string;
  description: string;
  type: number;
  returnsToStock?: boolean;
  active?: boolean;
}

export interface SupportData {
  warehouses: Warehouse[];
  reasons: Reason[];
}

export interface MovementSummary {
  id: number | string;
  code?: string;
  /** ListedMovementType (unknown codes pass through) */
  type?: ListedMovementType | string;
  /** MovementStatus (unknown codes pass through) */
  status?: MovementStatus | string;
  personId?: number;
  name?: string;
  badge?: string | number;
  warehouse?: string | null;
  createdAt?: string;
  createdBy?: string;
  completedAt?: string | null;
  similarity?: number | null;
  faceChecked?: boolean | null;
  /** "2x BOTINA, 1x LUVA" */
  items?: string;
}

export interface StockEntry {
  warehouse: string;
  materialId: number;
  quantity: number;
}

/** everything the device needs to work offline (/api/ppe/offline) */
export interface Bundle {
  generatedAt?: string;
  materials: Material[];
  people: PpePerson[];
  profiles: Profile[];
  holdings: Holding[];
  pending: MovementSummary[];
  stock: StockEntry[];
  support: SupportData;
}

export interface MovementItem {
  materialId: number;
  quantity: number;
  reasonId?: number;
}

export interface MovementBody {
  type: MovementType;
  personId: number;
  warehouse: string;
  items: MovementItem[];
  /** disposal only: the item is with the employee (personId); the stock does not change. Absent = false */
  fromEmployee?: boolean;
}

export const ConfirmationMode = { Password: 'password' } as const;

export interface CompleteBody {
  photo?: string;
  descriptor?: number[] | null;
  itemPhoto?: string;
  signature: string;
  warehouse?: string;
  mode?: typeof ConfirmationMode.Password;
  password?: string;
  /** the password was checked on this device (offline); the password itself is never queued */
  passwordCheckedOffline?: boolean;
}

export interface InventoryCount {
  materialId: number;
  counted: number;
}

export interface InventoryBody {
  warehouse: string;
  items: InventoryCount[];
  note: string;
}

export interface InventoryItem {
  id: number;
  code?: string;
  description: string;
  ca?: string | null;
  quantity: number;
}

export interface Inventory {
  warehouse: string;
  items: InventoryItem[];
}

export interface EmployeeRecord {
  employee: PpePerson;
  profiles: Profile[];
  holdings: Holding[];
}

export interface CompletionAnswer {
  similarity?: number | null;
  checked?: boolean;
  message?: string;
}

export interface Completion extends CompletionAnswer {
  offline: boolean;
  /** server id (term) when sent now */
  id?: number;
}

export interface DashboardTotals {
  pending?: number;
  overdueExchanges?: number;
  upcomingExchanges?: number;
  expiredCa?: number;
  expiringCa?: number;
  inUseWithExpiredCa?: number;
  lowStock?: number;
  inCirculation?: number;
  inStock?: number;
}

/** material form (Materials tab) */
export interface MaterialInput {
  code?: string;
  description: string;
  kind: string;
  ca: string | null;
  exchangeDays: number | null;
  minimumStock: number | null;
  tracksStock: boolean;
  active: boolean;
  /** the CA is not in the official base: save it anyway */
  manualCa?: boolean;
}

/** who queued an offline operation */
export type QueueAuth =
  | { type: typeof WarehouseAccessType.Manager; pk: string }
  | { type: typeof WarehouseAccessType.Portal; credential: string; login: string };

export const QueueItemType = {
  Movement: 'movement',
  Complete: 'complete',
  Inventory: 'inventory',
} as const;

interface QueueItemBase {
  offlineId: string;
  auth: QueueAuth;
  /** when it happened on the device */
  queuedAt: string;
  attempts?: number;
}

export type QueueItem =
  | (QueueItemBase & {
      type: typeof QueueItemType.Movement;
      localId: string;
      body: MovementBody;
      name: string;
      complete: (CompleteBody & { completedAt: string }) | null;
      serverId?: number;
    })
  | (QueueItemBase & { type: typeof QueueItemType.Complete; id: number; body: CompleteBody })
  | (QueueItemBase & { type: typeof QueueItemType.Inventory; body: InventoryBody });

export interface QueueFailure {
  message: string;
  at: string;
}
