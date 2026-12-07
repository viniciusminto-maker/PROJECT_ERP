/*
 * Inactivity (2.x): idle for 2 minutes on a screen with employee data (camera, timesheet, receipts, documents, PPE), the
 * app closes the open sheet and goes back to the menu. The root layout marks every touch on the screen.
 */
import { useEffect, useRef } from 'react';
import { closeSheet } from '@/components/Sheet';

export const IDLE_MS = 120_000;
let touchedAt = Date.now();

export function markTouch(): void {
  touchedAt = Date.now();
}

/** calls onExpire after 2 min without a touch (checked every 5 s); busy = flow in progress (does not count) */
export function useInactivity(onExpire: () => void, busy = false): void {
  const expire = useRef(onExpire);
  const busyRef = useRef(busy);
  useEffect(() => {
    expire.current = onExpire;
    busyRef.current = busy;
  });
  useEffect(() => {
    markTouch();
    const timer = setInterval(() => {
      if (busyRef.current || Date.now() - touchedAt < IDLE_MS) return;
      markTouch();
      closeSheet();
      expire.current();
    }, 5_000);
    return () => clearInterval(timer);
  }, []);
}
