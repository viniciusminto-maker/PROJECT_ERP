/* ---------- abono: só os eventos que o cálculo gerou nos dias marcados ---------- */
import { useMemo, useState } from "react";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { hm } from "../../utils/timesheet/hours";
import { codeLabel } from "../../utils/timesheet/dayFields";
import { idOrNull } from "../../utils/timesheet/grid";
import { allowanceDestinations, occurredEvents } from "../../utils/timesheet/allowance";
import type { Day, TimesheetOptions } from "../../model/timesheet";
import { Buttons, TimesheetModal } from "./TimesheetModal";
import type { Execute } from "./types";

export function Allowance({
  days,
  summary,
  pk,
  options,
  execute,
  onClose,
}: {
  days: Day[];
  summary: string;
  pk: number;
  options: TimesheetOptions;
  execute: Execute;
  onClose: () => void;
}) {
  const occurred = useMemo(() => occurredEvents(days), [days]);
  const destinations = useMemo(() => allowanceDestinations(options.events), [options.events]);
  const [origin, setOrigin] = useState(occurred.length === 1 ? String(occurred[0]?.id) : "");
  const [destination, setDestination] = useState("");
  const [justItem, setJustItem] = useState("");
  const [fullDay, setFullDay] = useState(true);
  const [hours, setHours] = useState("");
  const [error, setError] = useState("");

  if (!occurred.length)
    return (
      <TimesheetModal
        title="Abono"
        sub="Não há eventos calculados nos dias marcados para abonar. Confira se os dias já foram calculados (botão Calcular)."
        onClose={onClose}
        buttons={<Buttons onClose={onClose} ok="Entendi" onOk={onClose} />}
      />
    );
  return (
    <TimesheetModal
      title="Abono"
      sub={summary}
      onClose={onClose}
      buttons={
        <Buttons
          onClose={onClose}
          ok="Lançar abono"
          onOk={() => {
            if (!origin) return setError("Escolha o evento a abonar.");
            if (!destination) return setError("Escolha o evento de abono.");
            onClose();
            execute("/api/timesheet/allowance", {
              employeeId: pk,
              dates: days.map((d) => d.date),
              sourceEventId: idOrNull(origin),
              targetEventId: idOrNull(destination),
              justificationId: idOrNull(justItem),
              wholeDay: fullDay && !hours,
              hours,
            });
          }}
        />
      }
    >
      <Field label="Evento a abonar (ocorridos nos dias marcados)">
        <select value={origin} onChange={(e) => setOrigin(e.target.value)}>
          {occurred.length > 1 ? <option value="">— escolha —</option> : null}
          {occurred.map((e) => (
            <option key={e.id} value={String(e.id ?? 0)}>
              {e.code} – {e.description} ({hm(e.minutes)} em {e.days} dia{e.days > 1 ? "s" : ""})
            </option>
          ))}
        </select>
      </Field>
      <Field label="Lançar abono em">
        <select value={destination} onChange={(e) => setDestination(e.target.value)}>
          <option value="">— evento de abono —</option>
          {destinations.map((e) => (
            <option key={e.id} value={String(e.id ?? 0)}>
              {codeLabel(e)}
            </option>
          ))}
        </select>
      </Field>
      <Field label="Justificativa">
        <select value={justItem} onChange={(e) => setJustItem(e.target.value)}>
          <option value="">—</option>
          {options.justifications.map((j) => (
            <option key={j.id} value={String(j.id ?? 0)}>
              {codeLabel(j)}
            </option>
          ))}
        </select>
      </Field>
      <label className="ck">
        <input type="checkbox" checked={fullDay} onChange={(e) => setFullDay(e.target.checked)} />{" "}
        Abonar o total do evento no dia
      </label>
      <Field label="Ou só estas horas (HH:MM)">
        <input
          value={hours}
          maxLength={5}
          placeholder="00:00"
          onChange={(e) => setHours(e.target.value)}
        />
      </Field>
      <Notice text={error} />
    </TimesheetModal>
  );
}
