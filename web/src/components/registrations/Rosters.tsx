import { useEffect, useState } from "react";
import { formatDateBr, errorText } from "../../utils/format";
import { RegistrationList, WhoUses } from "./shared";
import type { RosterListItem } from "./othersTypes";
import { EditRoster } from "./EditRoster";
import { listRegistrations } from "../../service/registrations";

/* ================= ESCALAS ================= */
export function Rosters() {
  const [items, setItems] = useState<RosterListItem[] | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<number | "novo" | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    listRegistrations<RosterListItem[]>("rosters")
      .then((r) => setItems(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (edit !== null)
    return (
      <EditRoster
        id={edit === "novo" ? null : edit}
        list={items ?? []}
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
    <RegistrationList
      title="Escalas"
      sub="Escalas de revezamento (12x36, 6x1...): sequência de dias que se repete a partir do início do ciclo"
      columns={["Código", "Descrição", "Ciclo", "Início do ciclo", "Pessoas"]}
      items={items}
      error={error}
      empty={
        <>
          Nenhuma escala cadastrada. Clique em <b>Novo</b>.
        </>
      }
      onNewItem={() => setEdit("novo")}
      onOpen={(e) => setEdit(e.id)}
      row={(e) => [
        e.code,
        <b key="d">{e.description}</b>,
        `${e.workDays ?? 0} trabalho × ${e.restDays ?? 0} folga/descanso`,
        formatDateBr(e.start) || "—",
        <WhoUses key="q" type="roster" id={e.id} n={e.activeEmployeeCount} />,
      ]}
    />
  );
}
