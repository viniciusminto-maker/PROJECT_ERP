/* ---------- corrigir / excluir / restaurar uma batida ---------- */
import { useState } from "react";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { errorText, formatDateBr } from "../../utils/format";
import { normTime } from "../../utils/timesheet/hours";
import { lastReason, storeLS } from "../../utils/timesheet/storage";
import {
  fixExplanation,
  fixOkLabel,
  fixTitle,
  initialFixAction,
  needsFixJustification,
  punchActionUrl,
  removePunchUrl,
} from "../../utils/timesheet/fixPunch";
import { PUNCH_ORIGIN } from "../../constants/timesheet";
import type { Punch, TimesheetOptions } from "../../model/timesheet";
import { Buttons, TimesheetModal } from "./TimesheetModal";
import { JustificationSelect } from "./JustificationSelect";
import type { Execute } from "./types";

function ActionSelect({
  m,
  action,
  onAction,
}: {
  m: Punch;
  action: string;
  onAction: (v: string) => void;
}) {
  return (
    <Field label="O que fazer">
      <select value={action} onChange={(e) => onAction(e.target.value)}>
        {m.type === "F" ? (
          <>
            <option value="incluir">Incluir a batida que falta</option>
            <option value="excluir">Só remover a F.M.</option>
          </>
        ) : m.type === "D" ? (
          <option value="restaurar">Restaurar a batida</option>
        ) : (
          <>
            <option value="editar">Corrigir a hora</option>
            <option value="excluir">
              {m.type === "O" ? "Desconsiderar (excluir do cálculo)" : "Excluir a batida"}
            </option>
          </>
        )}
      </select>
    </Field>
  );
}

export function FixPunch({
  punch: m,
  day,
  pk,
  options,
  onNew,
  execute,
  call,
  onInclude,
  onClose,
}: {
  punch: Punch;
  day: string;
  pk: number;
  options: TimesheetOptions;
  onNew: () => Promise<string | null>;
  execute: Execute;
  call: (url: string, body?: unknown) => Promise<unknown>;
  onInclude: () => void;
  onClose: () => void;
}) {
  const [time, setTime] = useState(m.time);
  const [termination, setTermination] = useState(String(m.dayOffset || 0));
  const [action, setAction] = useState(initialFixAction(m));
  const [justItem, setJustItem] = useState(() => lastReason());
  const [error, setError] = useState("");
  const dateBr = formatDateBr(day);

  async function apply() {
    if (action === "incluir") return onInclude();
    if (action === "restaurar") {
      onClose();
      return void execute(punchActionUrl(m.id, "restore"));
    }
    if (m.type === "F") {
      onClose();
      return void execute(punchActionUrl(m.id, "delete"));
    }
    if (!justItem) return setError("Escolha a justificativa da correção.");
    storeLS("ultimoMotivo", justItem);
    const toRemove = removePunchUrl(m);
    if (action === "excluir") {
      onClose();
      return void execute(toRemove, { justificationId: Number(justItem) });
    }
    const h = normTime(time);
    if (!h) return setError("Hora inválida: use HH:MM.");
    if (h === m.time && Number(termination) === (m.dayOffset || 0)) return setError("Nada mudou.");
    try {
      // inclui a correta primeiro; só depois tira a antiga (se a inclusão falhar, nada se perde)
      await call("/api/timesheet/punches", {
        employeeId: pk,
        date: day,
        hours: [{ time: h, dayOffset: Number(termination) }],
        justificationId: Number(justItem),
      });
    } catch (e) {
      return setError(errorText(e));
    }
    onClose();
    execute(toRemove, { justificationId: Number(justItem) });
  }

  return (
    <TimesheetModal
      title={fixTitle(m, dateBr)}
      sub={fixExplanation(m, dateBr)}
      onClose={onClose}
      buttons={
        <Buttons
          onClose={onClose}
          ok={fixOkLabel(m, action)}
          danger={action === "excluir"}
          onOk={apply}
        />
      }
    >
      {action === "editar" ? (
        <>
          <Field label="Hora correta">
            <input value={time} maxLength={5} onChange={(e) => setTime(e.target.value)} autoFocus />
          </Field>
          <Field label="Pertence a">
            <select value={termination} onChange={(e) => setTermination(e.target.value)}>
              <option value="0">Mesmo dia</option>
              <option value="1">Dia seguinte</option>
              <option value="-1">Dia anterior</option>
            </select>
          </Field>
        </>
      ) : null}
      <ActionSelect m={m} action={action} onAction={setAction} />
      {needsFixJustification(m, action) ? (
        <Field label="Justificativa da correção *">
          <JustificationSelect
            value={justItem}
            onChange={setJustItem}
            reasons={options.punchReasons}
            onNew={onNew}
          />
        </Field>
      ) : null}
      {m.type !== "F" ? (
        <small style={{ color: "var(--text-muted-fg)" }}>
          Origem: {PUNCH_ORIGIN[m.type] ?? "—"}
          {m.clock ? " · " + m.clock : ""}
          {m.justification ? " · justificativa: " + m.justification : ""}
        </small>
      ) : null}
      <Notice text={error} />
    </TimesheetModal>
  );
}
