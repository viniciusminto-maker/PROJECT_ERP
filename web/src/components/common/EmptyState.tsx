import type { ReactNode } from "react";

/** lista vazia / carregando: ".empty-state" */
export function EmptyState({ children }: { children: ReactNode }) {
  return <div className="empty-state">{children}</div>;
}
