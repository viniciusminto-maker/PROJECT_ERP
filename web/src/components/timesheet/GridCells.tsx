/* células da grade: edição direta, campo trocável e as batidas do dia */
import type { ReactNode } from "react";
import { fieldList, type DayField } from "../../utils/timesheet/dayFields";
import { punchTitle } from "../../utils/timesheet/grid";
import { BAND, STATUS_CSS } from "../../constants/timesheet";
import type { Day, Punch, TimesheetOptions } from "../../model/timesheet";
import type { Editing } from "./types";

export type OnEdit = (field: "add" | DayField, day: string) => void;

export function InlineEdit({
  placeholder,
  list,
  onCancel,
  onConfirm,
}: {
  placeholder: string;
  list?: Array<{ code: number | string; name: string }>;
  onCancel: () => void;
  onConfirm: (v: string) => void;
}) {
  return (
    <>
      <input
        className="tr-inline tr-inline-lg"
        autoFocus
        placeholder={placeholder}
        list={list ? "tr-dl" : undefined}
        onKeyDown={(e) => {
          if (e.key === "Escape") onCancel();
          if (e.key === "Enter") {
            e.preventDefault();
            onConfirm(e.currentTarget.value);
          }
        }}
        onBlur={(e) => {
          if (!e.currentTarget.value) setTimeout(onCancel, 150);
        }}
      />
      {list ? (
        <datalist id="tr-dl">
          {list.map((x) => (
            <option key={String(x.code)} value={`${x.code} – ${x.name}`} />
          ))}
        </datalist>
      ) : null}
    </>
  );
}

export function EditableCell({
  field,
  d,
  value,
  title,
  editing: ed,
  options,
  onEdit,
  onCancel,
  onConfirm,
}: {
  field: DayField;
  d: Day;
  value: ReactNode;
  title: string;
  editing: Editing;
  options: TimesheetOptions | null;
  onEdit: OnEdit;
  onCancel: () => void;
  onConfirm: (v: string) => void;
}) {
  return ed?.field === field && ed.day === d.date && options ? (
    <td>
      <InlineEdit
        placeholder="código ou nome"
        list={fieldList(options, field)}
        onCancel={onCancel}
        onConfirm={onConfirm}
      />
    </td>
  ) : (
    <td className="tr-edit" title={title} onClick={() => onEdit(field, d.date)}>
      {value ?? "-"}
    </td>
  );
}

function PunchCell({
  m,
  d,
  cls,
  onPunch,
}: {
  m: Punch;
  d: Day;
  cls: string;
  onPunch: (m: Punch, day: string, el: HTMLElement) => void;
}) {
  const title = punchTitle(m);
  return (
    <td className={cls}>
      {m.location && m.location.lat != null && m.location.lng != null ? (
        <a
          className="tr-pin"
          href={`https://www.google.com/maps?q=${m.location.lat},${m.location.lng}`}
          target="_blank"
          rel="noopener noreferrer"
          title={`Local da batida no app${m.location.accuracy ? ` (±${m.location.accuracy} m)` : ""}: abrir no mapa`}
        >
          📍
        </a>
      ) : null}
      {m.type === "S" || m.type === "SD" ? (
        <span className={"tr-marca " + m.type} title={title}>
          {m.time}
          {m.dayOffset ? <sup>{m.dayOffset > 0 ? "+1" : "-1"}</sup> : null}
        </span>
      ) : (
        <span
          className={"tr-marca " + m.type}
          title={title}
          onClick={(e) => onPunch(m, d.date, e.currentTarget)}
        >
          {m.type === "F" ? "F.M." : m.time}
          {m.dayOffset ? <sup>{m.dayOffset > 0 ? "+1" : "-1"}</sup> : null}
        </span>
      )}
    </td>
  );
}

/** as colunas de batida do dia: edição direta, faixa (folga, férias...) ou uma célula por batida */
export function PunchCells({
  d,
  punches,
  nSlots,
  allowance,
  band,
  editing: ed,
  onEdit,
  onCancel,
  onConfirm,
  onPunch,
}: {
  d: Day;
  punches: Punch[];
  nSlots: number;
  allowance: boolean;
  band: boolean | string | undefined;
  editing: Editing;
  onEdit: OnEdit;
  onCancel: () => void;
  onConfirm: (v: string) => void;
  onPunch: (m: Punch, day: string, el: HTMLElement) => void;
}) {
  if (ed?.field === "add" && ed.day === d.date)
    return (
      <td colSpan={nSlots}>
        <InlineEdit
          placeholder="00:00 00:00 (Enter confirma, Esc cancela)"
          onCancel={onCancel}
          onConfirm={onConfirm}
        />
      </td>
    );
  if (band)
    return (
      <td colSpan={nSlots}>
        <span
          className={"tr-faixa " + (allowance ? "abonado" : STATUS_CSS[d.status])}
          title={
            allowance
              ? `Dia abonado${d.allowance?.reason ? ": " + d.allowance.reason : ""} — clique para incluir batidas`
              : "Clique para incluir batidas"
          }
          onClick={() => onEdit("add", d.date)}
        >
          {allowance
            ? `Abonado${d.allowance?.reason ? " – " + d.allowance.reason : ""}${d.allowance?.total ? " · " + d.allowance.total : ""}`
            : BAND[d.status]}
          {!allowance && d.status === "day_off" && d.activityName && String(d.activity) !== "5"
            ? " – " + d.activityName
            : ""}
        </span>
      </td>
    );
  return (
    <>
      {Array.from({ length: nSlots }, (_, k) => {
        const m = punches[k];
        const cls = k % 2 ? "tr-s" : "tr-e";
        if (!m)
          return (
            <td key={k} className={cls}>
              <span
                className="tr-vazio"
                title="Clique para incluir batida"
                onClick={() => onEdit("add", d.date)}
              >
                -
              </span>
            </td>
          );
        return <PunchCell key={k} m={m} d={d} cls={cls} onPunch={onPunch} />;
      })}
    </>
  );
}
