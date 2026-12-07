/* Pure rules of the warehouse screens (no React, no network), tested with `node --test`. */
import { isNetworkError } from '../api/request.ts';
import {
  MovementStatus,
  type Holding,
  type InventoryCount,
  type MovementItem,
  type Profile,
} from '../types/warehouse.ts';

/** material code length (zero padded) */
const MATERIAL_CODE_DIGITS = 4;

/** screen text of each movement status (the text the warehouse screens always showed) */
export const MOVEMENT_STATUS_LABEL: Record<MovementStatus, string> = {
  [MovementStatus.Pending]: 'PENDENTE',
  [MovementStatus.InTransit]: 'EM_TRANSITO',
  [MovementStatus.Completed]: 'CONCLUIDO',
  [MovementStatus.Cancelled]: 'CANCELADO',
};

/** screen text of a movement status (unknown codes are shown as they came) */
export const movementStatusLabel = (status: string | undefined): string =>
  status === undefined ? '' : (MOVEMENT_STATUS_LABEL[status as MovementStatus] ?? status);

/** counting row (delivery / return / disposal) */
export interface CountRow {
  id: number;
  description: string;
  max: number;
  info?: string;
}

/** error of the parts that need internet (report, dashboard, materials) */
export function needsNetwork(error: unknown): string {
  return isNetworkError(error)
    ? 'Esta parte precisa de internet.'
    : error instanceof Error
      ? error.message
      : String(error);
}

/** items with quantity > 0 (with the reason when the movement type asks for one) */
export function movementItems(
  quantities: Record<number, number>,
  reason: number | null,
  reasonType: number | null,
): MovementItem[] {
  return Object.entries(quantities)
    .filter(([, quantity]) => quantity > 0)
    .map(([materialId, quantity]) => ({
      materialId: Number(materialId),
      quantity,
      ...(reason && reasonType ? { reasonId: reason } : {}),
    }));
}

/** rows shown by the search (rows that already have a quantity stay visible) */
export function visibleRows(
  rows: CountRow[],
  search: string,
  quantities: Record<number, number>,
): CountRow[] {
  return rows.filter(
    (row) =>
      !search ||
      row.description.toLowerCase().includes(search.toLowerCase()) ||
      (quantities[row.id] ?? 0) > 0,
  );
}

/** delivery: pre-fills the role profile the person does not have or whose exchange is due by `dueBy` */
export function initialQuantities(
  profiles: Pick<Profile, 'materialId' | 'quantity'>[],
  holdings: Pick<Holding, 'materialId' | 'nextExchangeAt'>[],
  dueBy: string,
): Record<number, number> {
  const initial: Record<number, number> = {};
  for (const profile of profiles) {
    const holding = holdings.find((candidate) => candidate.materialId === profile.materialId);
    if (!holding || (holding.nextExchangeAt && holding.nextExchangeAt <= dueBy))
      initial[profile.materialId] = profile.quantity || 1;
  }
  return initial;
}

/** counts typed in the inventory (blank = untouched; comma accepted) */
export function countedEntries(counted: Record<number, string>): InventoryCount[] {
  return Object.entries(counted)
    .filter(([, value]) => value.trim() !== '')
    .map(([materialId, value]) => ({
      materialId: Number(materialId),
      counted: Number(value.replace(',', '.')),
    }));
}

/** is any count not a valid number (>= 0)? */
export const hasInvalidCount = (counts: InventoryCount[]): boolean =>
  counts.some((entry) => !Number.isFinite(entry.counted) || entry.counted < 0);

/** next free material code */
export const nextMaterialCode = (list: { code?: string | null }[]): string =>
  String(Math.max(0, ...list.map((material) => Number(material.code) || 0)) + 1).padStart(
    MATERIAL_CODE_DIGITS,
    '0',
  );

/** materials search: by description or exact CA */
export function filterMaterials<T extends { description: string; ca?: string | null }>(
  list: T[],
  search: string,
): T[] {
  return list.filter(
    (material) =>
      !search ||
      material.description.toLowerCase().includes(search.toLowerCase()) ||
      String(material.ca ?? '') === search,
  );
}
