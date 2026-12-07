/* Tabela do Tratamento coletivo: uma linha por inconsistência, com marcação */
import type { Dispatch, SetStateAction } from "react";
import { formatDateBr } from "../../utils/format";
import { key, type PendingItem } from "../../utils/routines/collective";
import { TYPES, NONE, color } from "./collectiveTypes";

export function CollectiveTable({
  vis,
  sel,
  setSel,
  toggle,
  onOpen,
}: {
  vis: PendingItem[];
  sel: Set<string>;
  setSel: Dispatch<SetStateAction<Set<string>>>;
  toggle: (k: string, on: boolean) => void;
  onOpen: (i: PendingItem) => void;
}) {
  return (
    <div className="rel-saida" style={{ padding: 0 }}>
      <table className="col-tab">
        <thead>
          <tr>
            <th>
              <input
                type="checkbox"
                checked={vis.length > 0 && vis.every((i) => sel.has(key(i)))}
                onChange={(e) =>
                  setSel((s) => {
                    const n = new Set(s);
                    for (const i of vis) {
                      if (e.target.checked) n.add(key(i));
                      else n.delete(key(i));
                    }
                    return n;
                  })
                }
                title="Marcar todas as visíveis"
              />
            </th>
            <th className="esq">Colaborador</th>
            <th>Data</th>
            <th className="esq">Inconsistência</th>
            <th className="esq">Detalhe</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {vis.length ? (
            vis.map((i) => {
              const [name, ic, c] = TYPES[i.type] ?? [
                i.type,
                "ti-alert-circle",
                "var(--text-muted)",
              ];
              return (
                <tr key={key(i)}>
                  <td>
                    <input
                      type="checkbox"
                      checked={sel.has(key(i))}
                      onChange={(e) => toggle(key(i), e.target.checked)}
                    />
                  </td>
                  <td className="esq">
                    <b>{i.name}</b>
                    <small>
                      {" "}
                      {i.badge} · {i.department}
                    </small>
                  </td>
                  <td>
                    {formatDateBr(i.date)}{" "}
                    <small>{NONE[new Date(i.date + "T12:00").getDay()]}</small>
                  </td>
                  <td className="esq">
                    <span className="col-tag" style={color(c)}>
                      <i className={"ti " + ic} /> {name}
                    </span>
                  </td>
                  <td className="esq">{i.detail}</td>
                  <td>
                    <button
                      className="btn ghost mini"
                      title="Abrir no tratamento individual"
                      onClick={() => onOpen(i)}
                    >
                      <i className="ti ti-external-link" />
                    </button>
                  </td>
                </tr>
              );
            })
          ) : (
            <tr>
              <td colSpan={6} className="vazio">
                Nenhuma inconsistência encontrada. 🎉
              </td>
            </tr>
          )}
        </tbody>
      </table>
    </div>
  );
}
