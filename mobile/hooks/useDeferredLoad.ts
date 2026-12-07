/*
 * Runs `load` after the render that mounted the screen (and again whenever `load` changes).
 * Why the setTimeout 0: `load` sets state, and the React Compiler lint (react-hooks/set-state-in-effect) does not
 * accept state set synchronously inside an effect. Deferring it one tick keeps the same behaviour (loads on open)
 * without a cascading render, and the timer is cleared if the screen goes away first.
 */
import { useEffect } from 'react';

export function useDeferredLoad(load: () => unknown, enabled = true): void {
  useEffect(() => {
    if (!enabled) return;
    const timer = setTimeout(load, 0);
    return () => clearTimeout(timer);
  }, [load, enabled]);
}
