/* Warehouse session (memory only; ends on sign out): survives switching between "Meus EPIs" and the warehouse */
import { useSyncExternalStore } from 'react';
import { logout } from '@/api/auth';
import { WarehouseAccessType, type WarehouseAccess } from '@/types/warehouse';

let current: WarehouseAccess | null = null;
const listeners = new Set<() => void>();
const notify = () => listeners.forEach((listener) => listener());

export function openWarehouseSession(access: WarehouseAccess): void {
  current = access;
  notify();
}

export function closeWarehouseSession(base: string): void {
  if (current?.type === WarehouseAccessType.Portal) logout(base, current.token);
  current = null;
  notify();
}

export function useWarehouseSession(): WarehouseAccess | null {
  return useSyncExternalStore(
    (listener) => {
      listeners.add(listener);
      return () => listeners.delete(listener);
    },
    () => current,
  );
}
