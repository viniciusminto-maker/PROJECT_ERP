/* ---------- incluir batidas em um ou vários dias (Enter confirma todos) ---------- */
import { useState } from "react";
import { Field } from "../common/Field";
import { shortDay, type ParsedTime } from "../../utils/timesheet/hours";
import { isValid } from "../../utils/timesheet/marks";
import { lastReason, storeLS } from "../../utils/timesheet/storage";
import { inclusionBatch } from "../../utils/timesheet/grid";
import type { Day, TimesheetOptions } from "../../model/timesheet";
import { Buttons, TimesheetModal } from "./TimesheetModal";
import { JustificationSelect } from "./JustificationSelect";
import type { InclusionRequest } from "./types";

function DaysTable({
  days,
  values,
  request,
  onValue,
}: {
  days: Day[];
  values: Record<string, string>;
  request: InclusionRequest;
  onValue: (day: string, v: string) => void;
}) {
  return (
    <div style={{ maxHeight: "46vh", overflow: "auto", marginTop: 6 }}>
      <table className="data-table" style={{ fontSize: 13 }}>
        <thead>
          <tr>
            <th>Dia</th>
            <th>Já tem</th>
            <th>Incluir (horas)</th>
          </tr>
        </thead>
        <tbody>
          {days.map((d) => (
            <tr key={d.date}>
              <td style={{ whiteSpace: "nowrap" }}>
                <b>{shortDay(d.date)}</b>
              </td>
              <td style={{ color: "var(--text-muted-fg)", fontSize: 12 }}>
                {d.punches
                  .filter(isValid)
                  .map((m) => m.time)
                  .join(" ") || "—"}
              </td>
              <td>
                <input
                  value={values[d.date] ?? ""}
                  placeholder="00:00 00:00"
                  autoComplete="off"
                  autoFocus={!request.pre && d.date === request.focus}
                  style={{ width: "100%" }}
                  onChange={(e) => onValue(d.date, e.target.value)}
                />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function IncludeBatch({
  request,
  options,
  onNew,
  onStore,
  onClose,
}: {
  request: InclusionRequest;
  options: TimesheetOptions;
  onNew: () => Promise<string | null>;
  onStore: (
    justification: number,
    days: Array<{ date: string; hours: ParsedTime[] }>,
  ) => Promise<string | null>;
  onClose: () => void;
}) {
  const { days } = request;
  const [justItem, setJustItem] = useState(() => lastReason());
  const [all, setAll] = useState(request.all ?? "");
  const [edited, setEdited] = useState<Set<string>>(
    () => new Set(request.all ? [] : Object.keys(request.pre ?? {})),
  );
  const [values, setValues] = useState<Record<string, string>>(() =>
    Object.fromEntries(days.map((d) => [d.date, request.pre?.[d.date] ?? request.all ?? ""])),
  );
  const [error, setError] = useState("");
  const [sending, setSending] = useState(false);

  async function handleConfirm() {
    if (sending) return;
    if (!justItem) return setError("Escolha a justificativa.");
    const batch = inclusionBatch(days, values);
    if (batch.error) return setError(batch.error);
    if (!batch.items.length) return setError("Digite pelo menos uma hora.");
    setSending(true);
    setError("");
    storeLS("ultimoMotivo", justItem);
    const failure = await onStore(Number(justItem), batch.items);
    if (failure) {
      setError(failure);
      setSending(false);
    }
  }

  const enter = (e: React.KeyboardEvent) => {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      handleConfirm();
    }
  };

  return (
    <TimesheetModal
      title={days.length > 1 ? `Incluir batidas em ${days.length} dias` : "Incluir batidas"}
      sub={
        <>
          Digite as horas de cada dia separadas por espaço (ex.: <b>08:00 12:00 13:00 17:00</b>).
          Hora menor que a anterior conta como dia seguinte (jornada que passa da meia-noite).{" "}
          <b>Enter confirma todos.</b>
        </>
      }
      width="min(640px,96vw)"
      onClose={onClose}
      buttons={
        <Buttons
          onClose={onClose}
          ok={
            <>
              <i className="ti ti-check" /> {days.length > 1 ? "Incluir em todos" : "Incluir"}
            </>
          }
          onOk={handleConfirm}
          busy={sending}
        />
      }
    >
      <div onKeyDown={enter}>
        <Field label="Justificativa *">
          <JustificationSelect
            value={justItem}
            onChange={setJustItem}
            reasons={options.punchReasons}
            onNew={onNew}
          />
        </Field>
        {days.length > 1 ? (
          <Field label="Mesmas horas para todos os dias">
            <input
              value={all}
              placeholder="ex.: 08:00 12:00 13:00 17:00"
              autoComplete="off"
              onChange={(e) => {
                const v = e.target.value;
                setAll(v);
                setValues((o) =>
                  Object.fromEntries(Object.entries(o).map(([k, x]) => [k, edited.has(k) ? x : v])),
                );
              }}
            />
          </Field>
        ) : null}
        <DaysTable
          days={days}
          values={values}
          request={request}
          onValue={(day, v) => {
            setEdited((s) => new Set(s).add(day));
            setValues((o) => ({ ...o, [day]: v }));
          }}
        />
        <div
          style={{ color: "var(--red-fg)", fontSize: 12.5, minHeight: 18, marginTop: 6 }}
          role="alert"
        >
          {error}
        </div>
      </div>
    </TimesheetModal>
  );
}
