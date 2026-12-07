/* Cadastros › Calendários de feriados (nacionais, estaduais e municipais) e Justificativas (de batidas e de abonos) */
import { useEffect, useState } from "react";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { errorText } from "../../utils/format";
import type { CalendarListItem } from "../../utils/registrations/calendars";
import { EditCalendar } from "./EditCalendar";
import { listRegistrations } from "../../service/registrations";

export { Justifications } from "./Justifications";

/* ================= CALENDÁRIOS ================= */
export function Calendars() {
  const [items, setItems] = useState<CalendarListItem[] | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<number | "novo" | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    listRegistrations<CalendarListItem[]>("calendars")
      .then((r) => setItems(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (edit !== null)
    return (
      <EditCalendar
        key={String(edit)}
        id={edit === "novo" ? null : edit}
        onClose={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
        onSaved={(id) => {
          setEdit(id);
          setN((x) => x + 1);
        }}
      />
    );
  return (
    <>
      <PageHeader
        title="Calendários de feriados"
        text="Feriados nacionais, estaduais e municipais usados no cálculo (cada colaborador usa o calendário do seu cadastro)"
      >
        <button className="btn primary" onClick={() => setEdit("novo")}>
          <i className="ti ti-plus" /> Novo calendário
        </button>
      </PageHeader>
      <Notice text={error} />
      {!items ? (
        error ? null : (
          <div className="empty-state">Carregando…</div>
        )
      ) : (
        <div className="panel-card">
          <div className="rolagem">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Código</th>
                  <th>Calendário</th>
                  <th>Feriados</th>
                  <th>Colaboradores</th>
                </tr>
              </thead>
              <tbody>
                {items.map((c) => (
                  <tr key={c.id} style={{ cursor: "pointer" }} onClick={() => setEdit(c.id)}>
                    <td className="cod">{c.code}</td>
                    <td>
                      <b>{c.description}</b>
                    </td>
                    <td>{c.holidayCount}</td>
                    <td>
                      <span className={"tag" + (c.activeEmployeeCount ? " azul" : "")}>
                        {c.activeEmployeeCount}
                      </span>
                    </td>
                  </tr>
                ))}
                {!items.length ? (
                  <tr>
                    <td colSpan={4}>Nenhum calendário.</td>
                  </tr>
                ) : null}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </>
  );
}
