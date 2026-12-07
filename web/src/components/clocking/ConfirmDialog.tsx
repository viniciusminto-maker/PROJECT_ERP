/* janela de confirmação do ponto: ".modal open" > ".box" de 380px, sem cabeçalho (igual ao #modal-confirm do painel atual) */
import { useEffect, type ReactNode } from "react";

export function ConfirmDialog({ onClose, children }: { onClose: () => void; children: ReactNode }) {
  useEffect(() => {
    const k = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, [onClose]);
  return (
    <div className="modal open" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div
        className="box"
        role="dialog"
        aria-modal="true"
        aria-label="Confirmar o ponto"
        style={{ maxWidth: 380 }}
      >
        {children}
      </div>
    </div>
  );
}
