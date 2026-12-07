/* Janelas de ações nos dias marcados: trocas, lançamento manual, restaurar e aprovar sugestões */
import { useState } from "react";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { lastReason, storeLS } from "../../utils/timesheet/storage";
import {
  codeLabel,
  dayFieldUrl,
  fieldList,
  FIELD_NAME,
  type DayField,
} from "../../utils/timesheet/dayFields";
import { idOrNull } from "../../utils/timesheet/grid";
import type { TimesheetOptions } from "../../model/timesheet";
import { Buttons, TimesheetModal } from "./TimesheetModal";
import { JustificationSelect } from "./JustificationSelect";
import type { Execute } from "./types";

/* ---------- troca de atividade / horário / parâmetro ---------- */
export function Swap({
  field,
  dates,
  summary,
  pk,
  options,
  execute,
  onClose,
}: {
  field: DayField;
  dates: string[];
  summary: string;
  pk: number;
  options: TimesheetOptions;
  execute: Execute;
  onClose: () => void;
}) {
  const [v, setV] = useState("");
  const [error, setError] = useState("");
  const name = FIELD_NAME[field];
  return (
    <TimesheetModal
      title={`Troca de ${name}`}
      sub={summary}
      onClose={onClose}
      buttons={
        <Buttons
          onClose={onClose}
          ok="Aplicar"
          onOk={() => {
            if (!v) return setError(`Escolha o(a) ${name}.`);
            onClose();
            execute(dayFieldUrl(field), { employeeId: pk, dates, value: idOrNull(v) });
          }}
        />
      }
    >
      <Field label={`Novo(a) ${name}`}>
        <select value={v} onChange={(e) => setV(e.target.value)} autoFocus>
          <option value="">— escolha —</option>
          {fieldList(options, field).map((x) => (
            <option key={x.value} value={x.value}>
              {x.code} – {x.name}
            </option>
          ))}
        </select>
      </Field>
      <Notice text={error} />
    </TimesheetModal>
  );
}

/* ---------- lançamento manual de evento ---------- */
export function Posting({
  dates,
  summary,
  pk,
  options,
  execute,
  onClose,
}: {
  dates: string[];
  summary: string;
  pk: number;
  options: TimesheetOptions;
  execute: Execute;
  onClose: () => void;
}) {
  const [ev, setEv] = useState("");
  const [hours, setHours] = useState("");
  const [error, setError] = useState("");
  return (
    <TimesheetModal
      title="Lançamento manual de evento"
      sub={
        <>
          {summary}
          <br />O valor é somado ao evento do dia (ou cria o evento).
        </>
      }
      onClose={onClose}
      buttons={
        <Buttons
          onClose={onClose}
          ok="Lançar"
          onOk={() => {
            if (!ev || !hours.trim()) return setError("Escolha o evento e informe as horas.");
            onClose();
            execute("/api/timesheet/posting", {
              employeeId: pk,
              dates,
              eventId: idOrNull(ev),
              hours,
            });
          }}
        />
      }
    >
      <Field label="Evento">
        <select value={ev} onChange={(e) => setEv(e.target.value)} autoFocus>
          <option value="">— escolha —</option>
          {options.events.map((e) => (
            <option key={e.id} value={String(e.id ?? 0)}>
              {codeLabel(e)}
            </option>
          ))}
        </select>
      </Field>
      <Field label="Horas (HH:MM)">
        <input
          value={hours}
          maxLength={6}
          placeholder="00:00"
          onChange={(e) => setHours(e.target.value)}
        />
      </Field>
      <Notice text={error} />
    </TimesheetModal>
  );
}

/* ---------- restaurar dias ---------- */
const RESTORE_OPTIONS: Array<[string, string, boolean]> = [
  ["punches", "Remover batidas incluídas manualmente", true],
  ["schedule", "Voltar o horário do cadastro", false],
  ["activity", "Voltar a atividade padrão", false],
  ["parameter", "Voltar o parâmetro do cadastro", false],
  ["rollover", "Voltar a virada do horário", false],
  ["allowances", "Remover também os abonos", false],
];
export function Restore({
  dates,
  summary,
  pk,
  execute,
  onClose,
}: {
  dates: string[];
  summary: string;
  pk: number;
  execute: Execute;
  onClose: () => void;
}) {
  const [o, setO] = useState<Record<string, boolean>>(() =>
    Object.fromEntries(RESTORE_OPTIONS.map(([k, , v]) => [k, v])),
  );
  return (
    <TimesheetModal
      title="Restaurar dias"
      sub={
        <>
          {summary}
          <br />
          Desfaz as alterações manuais e recalcula.
        </>
      }
      onClose={onClose}
      buttons={
        <Buttons
          onClose={onClose}
          ok="Restaurar"
          danger
          onOk={() => {
            onClose();
            execute("/api/timesheet/restore", { employeeId: pk, dates, options: o });
          }}
        />
      }
    >
      {RESTORE_OPTIONS.map(([k, t]) => (
        <label key={k} className="ck">
          <input
            type="checkbox"
            checked={!!o[k]}
            onChange={(e) => setO({ ...o, [k]: e.target.checked })}
          />{" "}
          {t}
        </label>
      ))}
    </TimesheetModal>
  );
}

/* ---------- aprovar sugestões ---------- */
export function ApproveSuggestions({
  text,
  options,
  onNew,
  onApprove,
  onClose,
}: {
  text: string;
  options: TimesheetOptions;
  onNew: () => Promise<string | null>;
  onApprove: (justItem: number) => void;
  onClose: () => void;
}) {
  const [justItem, setJustItem] = useState(() => lastReason());
  const [error, setError] = useState("");
  return (
    <TimesheetModal
      title="Aprovar sugestões"
      sub={text}
      onClose={onClose}
      buttons={
        <Buttons
          onClose={onClose}
          ok="Aprovar"
          onOk={() => {
            if (!justItem) return setError("Escolha a justificativa das inclusões.");
            storeLS("ultimoMotivo", justItem);
            onClose();
            onApprove(Number(justItem));
          }}
        />
      }
    >
      <Field label="Justificativa *">
        <JustificationSelect
          value={justItem}
          onChange={setJustItem}
          reasons={options.punchReasons}
          onNew={onNew}
        />
      </Field>
      <Notice text={error} />
    </TimesheetModal>
  );
}
