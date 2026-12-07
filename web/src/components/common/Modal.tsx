/* Peças comuns das telas — mesma estrutura e classes do painel atual (src/index.html e src/css/*.css) */
import { useEffect, type ReactNode } from "react";

/** janela: ".modal open" > ".box" com ".box-head" (título e ×), ".box-body" e ".box-foot" (botões) */
export function Modal({
  title,
  subtitle,
  isOpen,
  onClose,
  children,
  footer,
  wide,
  width,
}: {
  title: ReactNode;
  subtitle?: ReactNode;
  isOpen: boolean;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
  wide?: boolean;
  width?: number;
}) {
  useEffect(() => {
    if (!isOpen) return;
    const k = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, [isOpen, onClose]);
  if (!isOpen) return null;
  return (
    <div className="modal open" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div
        className="box"
        role="dialog"
        aria-modal="true"
        aria-label={typeof title === "string" ? title : undefined}
        style={width ? { maxWidth: width } : wide ? { maxWidth: 1100 } : undefined}
      >
        <div className="box-head">
          <div style={{ flex: 1 }}>
            <h3>{title}</h3>
            {subtitle ? <p>{subtitle}</p> : null}
          </div>
          <button className="close-x" type="button" aria-label="Fechar" onClick={onClose}>
            <i className="ti ti-x" />
          </button>
        </div>
        <div className="box-body">{children}</div>
        {footer ? <div className="box-foot">{footer}</div> : null}
      </div>
    </div>
  );
}
