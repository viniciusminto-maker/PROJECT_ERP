import { useEffect, type ReactNode } from "react";
import { createPortal } from "react-dom";

/** janela do tratamento (igual ao painel atual): ".tr-modal.aberto > .caixa" com h3, p.sub, o corpo e ".botoes" */
export function TimesheetModal({
  title,
  sub,
  onClose,
  children,
  buttons,
  width,
}: {
  title: ReactNode;
  sub?: ReactNode;
  onClose: () => void;
  children?: ReactNode;
  buttons: ReactNode;
  width?: string;
}) {
  useEffect(() => {
    const k = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, [onClose]);
  // como no painel atual, a janela fica direto no body (fora da ".view": as caixinhas não viram switch)
  return createPortal(
    <div className="tr-modal aberto" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div
        className="caixa"
        role="dialog"
        aria-modal="true"
        aria-label={typeof title === "string" ? title : undefined}
        style={width ? { width: width } : undefined}
      >
        <h3>{title}</h3>
        {sub !== undefined ? <p className="sub">{sub}</p> : null}
        <div>{children}</div>
        <div className="botoes">{buttons}</div>
      </div>
    </div>,
    document.body,
  );
}

export function Buttons({
  onClose,
  ok,
  danger,
  onOk,
  busy,
}: {
  onClose: () => void;
  ok: ReactNode;
  danger?: boolean;
  onOk: () => void;
  busy?: boolean;
}) {
  return (
    <>
      <button className="btn ghost" onClick={onClose}>
        Cancelar
      </button>
      <button className={"btn " + (danger ? "perigo" : "primary")} onClick={onOk} disabled={busy}>
        {ok}
      </button>
    </>
  );
}
