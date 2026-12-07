/* Tipos do EPI no contrato novo da API (/api/ppe/...): apoio, material, colaborador, movimentos, estoque e painel */

/* ---------- valores (enums) ---------- */
/** tipo do movimento */
export type MovementType = "DELIVERY" | "RETURN" | "TRANSFER" | "DISPOSAL";
/** situação do movimento */
export type MovementStatus = "PENDING" | "IN_TRANSIT" | "COMPLETED" | "CANCELLED";

/* ---------- apoio (GET /api/ppe/support) ---------- */
export interface Warehouse {
  code: string;
  description: string;
  active: boolean;
}
export interface Reason {
  id: number;
  code: string;
  description: string;
  /** 0 entrega, 1 devolução, 2 perda, 3 descarte */
  type: number;
  active: boolean;
  returnsToStock?: boolean;
}
export interface PpeSettings {
  deliveryText?: string | null;
  returnText?: string | null;
  transferText?: string | null;
  disposalText?: string | null;
  caAlertDays?: number;
  replacementAlertDays?: number;
  blocksWithoutStock?: boolean;
}
/** situação da base oficial de CA (null com o master fora) */
export interface CaRegistryStatus {
  caCount: number;
  updatedAt?: string | null;
  updating?: boolean;
}
export interface SupportData {
  warehouses: Warehouse[];
  reasons: Reason[];
  settings?: PpeSettings | null;
  caRegistry?: CaRegistryStatus | null;
}

/* ---------- material (lista, ficha, painel, catálogo) ---------- */
export interface Material {
  id: number;
  code: string;
  description: string;
  type: string;
  caNumber?: string | null;
  caValidUntil?: string | null;
  caStatus?: string | null;
  caManufacturer?: string | null;
  caEquipment?: string | null;
  replacementDays?: number | null;
  unitPrice?: number | null;
  minimumStock?: number;
  maxRequest?: number | null;
  controlsStock?: boolean;
  active?: boolean;
  hasPhoto?: boolean;
  photoSource?: string | null;
  stock?: number;
  /** saldo por almoxarifado ({ "1": 5 }) */
  stockByWarehouse?: Record<string, number>;
  inCirculation?: number;
  caOfficial?: boolean;
  caExpired?: boolean;
  caDaysLeft?: number | null;
}
/** GET /api/ppe/materials/{id} */
export interface MaterialDetail {
  material: Material;
  stock: Array<{ warehouse: string; description: string; quantity: number; location?: string }>;
  officialCa?: OfficialCa | null;
}
/** resposta de salvar (material, perfil): { id, message } */
export interface SaveResult {
  id: number;
  message?: string;
}
/** respostas só com a mensagem (almoxarifado, parâmetros, entrada, cancelamento...) */
export interface MessageResult {
  message?: string;
}

/* ---------- colaborador (GET /api/ppe/employees?q=) ---------- */
export interface Worker {
  personId: number;
  name: string;
  badge?: number | string | null;
  jobTitle?: string | null;
  company?: string | null;
  hasFace?: boolean;
}

/* ---------- câmera: foto da pessoa (com o rosto) e, se pedir, do item ---------- */
export interface Photos {
  photo: string;
  faceDescriptor: number[] | null;
  itemPhoto: string | null;
}

/* ---------- confirmação de um movimento (corpo da conclusão): leitura facial (fotos) ou senha + a assinatura ---------- */
export type ConfirmData =
  | { mode: "password"; password: string; signature: string }
  | { photo: string; faceDescriptor: number[] | null; itemPhoto: string | null; signature: string };

/* ---------- estoque (GET /api/ppe/stock, /api/ppe/inventory) ---------- */
export interface StockItem extends Material {
  quantity: number;
  /** texto "almox: qtd" de cada almoxarifado */
  byWarehouse?: string | null;
}
export interface Transaction {
  happenedAt: string;
  description: string;
  /** DELIVERY, RETURN, DISPOSAL, TRANSFER_IN, TRANSFER_OUT, STOCK_IN, ADJUSTMENT, INVENTORY */
  type: string;
  quantity: number;
  warehouse?: string | null;
  destinationWarehouse?: string | null;
  user?: string | null;
  notes?: string | null;
  movementId?: number | null;
}
export interface StockData {
  items: StockItem[];
  transactions: Transaction[];
}
export interface InventoryHistory {
  id: number;
  code: string;
  notes?: string | null;
  createdAt: string;
  createdBy?: string | null;
  itemCount: number;
  divergentCount: number;
  difference: number;
}
export interface InventoryScreen {
  warehouse?: string;
  items: StockItem[];
  history: InventoryHistory[];
}
export interface InventoryResult {
  id: number;
  code?: string;
  divergentCount?: number;
  duplicate?: boolean;
  message?: string;
}

/* ---------- entrega e devolução: a pessoa aberta (GET /api/ppe/employees/{personId}) ---------- */
export interface Possession {
  materialId: number;
  description: string;
  caNumber?: string | null;
  balance: number;
  lastDelivery?: string | null;
  nextReplacement?: string | null;
  hasPhoto?: boolean;
  type?: string;
}
export interface PersonMovement {
  id: number;
  code: string;
  type: MovementType | string;
  status: MovementStatus | string;
  items: string;
  faceSimilarity?: number | null;
  createdAt: string;
  completedAt?: string | null;
}
export interface ProfileItem {
  materialId: number;
  quantity: number;
  replacementDays?: number | null;
  profiles?: string | null;
}
export interface PersonData {
  employee: {
    personId: number;
    name: string;
    badge?: number | string | null;
    jobTitle?: string | null;
    jobTitleId?: number | null;
    company?: string | null;
    companyId?: number | null;
    hasFace?: boolean;
  };
  materials: Material[];
  possession: Possession[];
  profile: ProfileItem[];
  history: PersonMovement[];
}

/* ---------- movimentos ---------- */
/** item da lista GET /api/ppe/movements */
export interface MovementSummary {
  id: number;
  code: string;
  type: MovementType | string;
  status: MovementStatus | string;
  personId?: number;
  name: string;
  badge?: number | string | null;
  warehouse?: string | null;
  destinationWarehouse?: string | null;
  items: string;
  quantity?: number;
  createdAt: string;
  createdBy?: string | null;
  completedAt?: string | null;
  completedBy?: string | null;
  faceSimilarity?: number | null;
  faceChecked?: boolean | null;
}
/** item de GET /api/ppe/movements/{id} (só o que a tela usa) */
export interface MovementItem {
  materialId: number;
  materialCode?: string;
  description?: string;
  quantity: number;
}
export interface MovementDetail {
  movement: { id: number; code: string; type: string; status: string } & Record<string, unknown>;
  items: MovementItem[];
}
export interface MovementCreated {
  id: number;
  duplicate?: boolean;
  message?: string;
}
export interface MovementCompleted {
  faceSimilarity?: number | null;
  faceChecked?: boolean | null;
  duplicate?: boolean;
  message?: string;
}

/* ---------- cadastros: CA da base oficial, perfis por cargo ---------- */
export interface OfficialCa {
  number: string;
  validUntil?: string | null;
  status?: string | null;
  manufacturer?: string | null;
  equipment?: string | null;
  description?: string | null;
  brand?: string | null;
  reference?: string | null;
  color?: string | null;
  approvedFor?: string | null;
  standard?: string | null;
  nature?: string | null;
}
export interface Profile {
  id?: number;
  code: string;
  description: string;
  active?: boolean;
  materials: Array<{
    profileId?: number;
    materialId: number;
    quantity: number;
    replacementDays?: number | null;
    description?: string | null;
    caNumber?: string | null;
  }>;
  jobTitles: Array<{ profileId?: number; jobTitleId: number; description?: string | null }>;
}
export interface JobTitle {
  id: number;
  code?: number | null;
  description: string;
  activeEmployeeCount: number;
  profiles?: string | null;
}

/* ---------- gestores de materiais (GET /api/ppe/managers) ---------- */
export interface Manager {
  personId: number;
  name: string;
  badge?: number | string | null;
  since?: string | null;
  grantedBy?: string | null;
}

/* ---------- painel (GET /api/ppe/panel) ---------- */
export interface PanelPossession {
  personId: number;
  name: string;
  badge?: number | string | null;
  jobTitle?: string | null;
  materialId: number;
  description: string;
  caNumber?: string | null;
  balance: number;
  lastDelivery?: string | null;
  nextReplacement?: string | null;
}
export interface PanelData {
  settings: { caAlertDays: number; replacementAlertDays: number };
  totals: Record<
    | "materials"
    | "withCa"
    | "caExpired"
    | "caExpiring"
    | "stock"
    | "inCirculation"
    | "lowStock"
    | "replacementOverdue"
    | "replacementSoon"
    | "possessionCaExpired"
    | "pending"
    | "inTransit",
    number
  >;
  caExpired: Material[];
  caExpiring: Material[];
  lowStock: Material[];
  possession: PanelPossession[];
  possessionCaExpired?: PanelPossession[];
  monthly?: Array<{ month: string; type: string; quantity: number }>;
  caRegistry?: CaRegistryStatus | null;
}
