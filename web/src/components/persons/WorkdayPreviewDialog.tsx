/* Prévia do histórico da jornada (a API responde 409 + prévia quando a mudança ajusta o histórico) */
import { createPortal } from "react-dom";
import { formatDateBr } from "../../utils/format";
import { Modal } from "../common/Modal";
import type { Preview } from "./sectionTypes";

export function PreviewDialog({
  title,
  p,
  ok,
  onYes,
  onNo,
}: {
  title: string;
  p: Preview;
  ok: string;
  onYes: () => void;
  onNo: () => void;
}) {
  // fora do #modal-novo (camada fixa da tela): a janela fica por cima de tudo, como no painel atual
  return createPortal(
    <Modal
      title={title}
      subtitle={p.message}
      isOpen
      onClose={onNo}
      width={680}
      footer={
        <>
          <button type="button" className="btn ghost" onClick={onNo}>
            Cancelar
          </button>
          <button type="button" className="btn primary" onClick={onYes}>
            {ok}
          </button>
        </>
      }
    >
      {(p.alerts ?? []).map((a, i) => (
        <div key={i} className="aviso" style={{ margin: "6px 0" }}>
          <i className="ti ti-alert-triangle" />
          <span>{a}</span>
        </div>
      ))}
      {p.preview ? (
        <>
          <b style={{ fontSize: 13 }}>Como o histórico vai ficar:</b>
          <table className="px-hist" style={{ marginTop: 6 }}>
            <thead>
              <tr>
                <th>Tipo</th>
                <th>Jornada</th>
                <th>De</th>
                <th>Até</th>
              </tr>
            </thead>
            <tbody>
              {[...p.preview].reverse().map((h, i) => (
                <tr key={i} className={h.isNew ? "novo" : ""}>
                  <td>{h.type === "E" ? "Escala" : "Horário"}</td>
                  <td>{h.description}</td>
                  <td>{formatDateBr(h.start)}</td>
                  <td>{h.end ? formatDateBr(h.end) : "em diante"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      ) : null}
    </Modal>,
    document.body,
  );
}
