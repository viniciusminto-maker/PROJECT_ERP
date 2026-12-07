/* ---------- buscar colaborador (↑ ↓ e Enter) ---------- */
import { useState } from "react";
import { searchEmployees } from "../../utils/timesheet/grid";
import type { Employee } from "../../model/timesheet";
import { TimesheetModal } from "./TimesheetModal";

export function Search({
  list,
  onChoose,
  onClose,
}: {
  list: Employee[];
  onChoose: (i: number) => void;
  onClose: () => void;
}) {
  const [q, setQ] = useState("");
  const [focus, setFocus] = useState(0);
  const matches = searchEmployees(list, q);
  const f = Math.min(focus, Math.max(0, matches.length - 1));
  return (
    <TimesheetModal
      title="Buscar colaborador"
      sub="Digite parte do nome ou o crachá. Use ↑ ↓ e Enter."
      onClose={onClose}
      buttons={
        <button className="btn ghost" onClick={onClose}>
          Fechar
        </button>
      }
    >
      <input
        className="f"
        style={{
          width: "100%",
          height: 38,
          border: "1px solid var(--border-strong-bd)",
          borderRadius: 8,
          padding: "0 10px",
        }}
        autoFocus
        value={q}
        placeholder="Nome ou crachá…"
        onChange={(e) => {
          setQ(e.target.value);
          setFocus(0);
        }}
        onKeyDown={(e) => {
          if (e.key === "ArrowDown") {
            e.preventDefault();
            setFocus(Math.min(f + 1, matches.length - 1));
          }
          if (e.key === "ArrowUp") {
            e.preventDefault();
            setFocus(Math.max(f - 1, 0));
          }
          const a = matches[f];
          if (e.key === "Enter" && a) onChoose(a.i);
        }}
      />
      <div className="tr-busca-lista">
        {matches.length ? (
          matches.map((x, k) => (
            <div
              key={x.id}
              style={k === f ? { background: "#16263b" } : undefined}
              onClick={() => onChoose(x.i)}
            >
              <b>{x.name}</b>{" "}
              <small>
                crachá {x.badge ?? ""}
                {x.company ? " · " + x.company : ""}
                {x.dismissed ? " · desligado" : ""}
              </small>
            </div>
          ))
        ) : (
          <div style={{ cursor: "default" }}>Nenhum colaborador encontrado.</div>
        )}
      </div>
    </TimesheetModal>
  );
}
