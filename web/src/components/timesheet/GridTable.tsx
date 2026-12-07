/* ---------- a grade ---------- */
import type { ReactNode } from "react";
import { formatDateBr } from "../../utils/format";
import { isExcused, isValid } from "../../utils/timesheet/marks";
import { dayPunches, slotCount, type Sugs } from "../../utils/timesheet/grid";
import type { DayField } from "../../utils/timesheet/dayFields";
import { BAND, STATUS_CSS, STATUS_LABEL } from "../../constants/timesheet";
import type { Day, Grid, Punch, TimesheetOptions } from "../../model/timesheet";
import { EditableCell, PunchCells } from "./GridCells";
import { DayDetail } from "./DayDetail";
import type { Editing } from "./types";

interface GridProps {
  grid: Grid;
  fm: boolean;
  sel: Set<string>;
  sugs: Sugs | null;
  openItems: Set<string>;
  editing: Editing;
  options: TimesheetOptions | null;
  everyone: boolean;
  onAll: () => void;
  onToggleDay: (day: string, interval: boolean) => void;
  onOpen: (day: string) => void;
  onEdit: (field: "add" | DayField, day: string) => void;
  onCancelEdit: () => void;
  onConfirmEdit: (v: string) => void;
  onPunch: (m: Punch, day: string, el: HTMLElement) => void;
  onEvent: (day: string) => void;
}

function GridHead({ p, nSlots }: { p: GridProps; nSlots: number }) {
  return (
    <thead>
      <tr>
        <th>
          <input
            type="checkbox"
            checked={p.everyone}
            onChange={p.onAll}
            title="Marcar/desmarcar todos"
          />
        </th>
        <th>Status</th>
        <th />
        <th className="esq">Data</th>
        <th>Jornada</th>
        <th>Hora</th>
        <th>Atv</th>
        <th>Par</th>
        {Array.from({ length: nSlots }, (_, k) => (
          <th key={k} className={k % 2 ? "tr-s" : "tr-e"}>
            {Math.floor(k / 2) + 1}ª {k % 2 ? "S" : "E"}
          </th>
        ))}
        {p.grid.columns.map((col, i) => (
          <th key={"c" + i}>{col}</th>
        ))}
        <th className="esq">Outros eventos</th>
      </tr>
    </thead>
  );
}

function DayRow({
  p,
  d,
  punches,
  nSlots,
}: {
  p: GridProps;
  d: Day;
  punches: Punch[];
  nSlots: number;
}) {
  const G = p.grid;
  const allowance = isExcused(d);
  const [ico, heading] = STATUS_LABEL[allowance ? "excused" : d.status] ?? STATUS_LABEL.ok;
  const noPunch = !punches.some(isValid);
  const band = (allowance || BAND[d.status]) && noPunch;
  const suggestionResult = p.sugs?.get(d.date)?.result;
  const checked = p.sel.has(d.date);
  const isOpen = p.openItems.has(d.date);
  const cell = (field: DayField, value: ReactNode, title: string) => (
    <EditableCell
      field={field}
      d={d}
      value={value}
      title={title}
      editing={p.editing}
      options={p.options}
      onEdit={p.onEdit}
      onCancel={p.onCancelEdit}
      onConfirm={p.onConfirmEdit}
    />
  );
  return (
    <tr
      data-dia={d.date}
      className={
        (checked ? "sel" : "") +
        (suggestionResult ? (suggestionResult.ok ? " tr-sug-ok" : " tr-sug-desvio") : "")
      }
      title={suggestionResult ? "Sugestão: " + suggestionResult.text : undefined}
    >
      <td
        className="tr-selcel"
        onClick={(e) => {
          if (!(e.target instanceof HTMLInputElement)) p.onToggleDay(d.date, e.shiftKey);
        }}
      >
        <input
          type="checkbox"
          checked={checked}
          onChange={() => {}}
          onClick={(e) => {
            e.stopPropagation();
            p.onToggleDay(d.date, e.shiftKey);
          }}
          aria-label={"Marcar " + formatDateBr(d.date)}
        />
      </td>
      <td>
        <i className={`ti ${ico} tr-st ${STATUS_CSS[d.status]}`} title={heading} />
      </td>
      <td>
        <button
          type="button"
          className="tr-det"
          onClick={() => p.onOpen(d.date)}
          title="Detalhar"
          aria-expanded={isOpen}
        >
          <i className={"ti ti-chevron-" + (isOpen ? "down" : "right")} />
        </button>
      </td>
      <td
        className="esq tr-diasel"
        onClick={(e) => p.onToggleDay(d.date, e.shiftKey)}
        title="Clique para marcar/desmarcar o dia (Shift+clique marca um intervalo)"
      >
        <span className="dsem">{d.weekday}</span>
        <small>{formatDateBr(d.date)}</small>
      </td>
      <td>{d.workday}</td>
      {cell("horario", d.schedule, "Clique para trocar o horário do dia (digite código ou nome)")}
      {cell("atividade", d.activity, `${d.activityName ?? ""}: clique para trocar a atividade`)}
      {cell(
        "parametro",
        d.parameter,
        "Clique para trocar o parâmetro do dia (digite código ou nome)",
      )}
      <PunchCells
        d={d}
        punches={punches}
        nSlots={nSlots}
        allowance={allowance}
        band={band}
        editing={p.editing}
        onEdit={p.onEdit}
        onCancel={p.onCancelEdit}
        onConfirm={p.onConfirmEdit}
        onPunch={p.onPunch}
      />
      {d.columnTotals.map((v, i) =>
        v ? (
          <td
            key={"e" + i}
            className="tr-ev tr-evclk"
            title={`${G.columns[i] ?? ""}: ${v} — clique para abonar/tratar`}
            onClick={() => p.onEvent(d.date)}
          >
            {v}
          </td>
        ) : (
          <td key={"e" + i} className="tr-ev">
            -
          </td>
        ),
      )}
      <td className="esq tr-outros">
        {d.others.length
          ? d.others.map((o, i) => (
              <span
                key={i}
                className="tr-evchip"
                title={`${o.description} — clique para abonar/tratar`}
                onClick={() => p.onEvent(d.date)}
              >
                <i>{o.code ?? ""}</i>
                {o.description} <b>{o.total}</b>
              </span>
            ))
          : "-"}
      </td>
    </tr>
  );
}

export function GridTable(p: GridProps) {
  const G = p.grid;
  const byDay = new Map(G.days.map((d) => [d.date, dayPunches(d, p.fm, p.sugs?.get(d.date))]));
  const nSlots = slotCount([...byDay.values()]);
  const nCols = 9 + nSlots + G.columns.length;

  return (
    <table>
      <GridHead p={p} nSlots={nSlots} />
      <tbody>
        {G.days.map((d) => [
          <DayRow key={d.date} p={p} d={d} punches={byDay.get(d.date) ?? []} nSlots={nSlots} />,
          p.openItems.has(d.date) ? <DayDetail key={d.date + "-det"} d={d} nCols={nCols} /> : null,
        ])}
      </tbody>
      <tfoot>
        <tr>
          <th colSpan={8 + nSlots} className="esq">
            Totais do período
          </th>
          {G.totals.map((t, i) => (
            <th key={i}>{t ?? "-"}</th>
          ))}
          <th />
        </tr>
      </tfoot>
    </table>
  );
}
