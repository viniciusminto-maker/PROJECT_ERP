/* Cadastros › Horários: jornada por dia da semana (dia 1/2/3 nas marcações que passam da meia-noite), virada, refeição flexível */
import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { TYPES, type ScheduleListItem } from "../../utils/registrations/schedules";
import { RegistrationList, WhoUses } from "./shared";
import { EditSchedule } from "./EditSchedule";
import { listRegistrations } from "../../service/registrations";

export function Schedules() {
  const [items, setItems] = useState<ScheduleListItem[] | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<{ id: number | null; duplicar: boolean } | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    listRegistrations<ScheduleListItem[]>("schedules")
      .then((r) => setItems(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (edit)
    return (
      <EditSchedule
        key={`${edit.id}-${edit.duplicar}`}
        id={edit.id}
        duplicate={edit.duplicar}
        list={items ?? []}
        onClose={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
        onSaved={(id) => {
          setEdit({ id, duplicar: false });
          setN((x) => x + 1);
        }}
      />
    );
  return (
    <RegistrationList
      title="Horários"
      sub="Jornadas de trabalho por dia da semana, viradas e intervalos"
      columns={["Código", "Nome", "Tipo", "Jornada semanal", "Pessoas"]}
      items={items}
      error={error}
      empty={
        <>
          Nenhum horário cadastrado. Clique em <b>Novo</b>.
        </>
      }
      onNewItem={() => setEdit({ id: null, duplicar: false })}
      onOpen={(h) => setEdit({ id: h.id, duplicar: false })}
      row={(h) => [
        h.code,
        <span key="n">
          <b>{h.description}</b>
          <div className="muted">{h.summary}</div>
        </span>,
        <span key="t" className={"tag " + (TYPES[h.type]?.tag ?? "")}>
          {TYPES[h.type]?.nome ?? h.type}
        </span>,
        h.weeklyHours,
        <WhoUses key="q" type="schedule" id={h.id} n={h.activeEmployeeCount} />,
      ]}
      action={(h) => (
        <button
          className="btn ghost"
          title="Duplicar"
          aria-label="Duplicar"
          onClick={(e) => {
            e.stopPropagation();
            setEdit({ id: h.id, duplicar: true });
          }}
        >
          <i className="ti ti-copy" />
        </button>
      )}
    />
  );
}
