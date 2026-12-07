/* Uma linha do Ponto diário: colaborador, jornada, batidas (com inclusão rápida), eventos e situação */
import type { DailyItem, DailyPunch } from "../../model/routines";
import { eventSourceLabel, isPending } from "../../utils/routines/daily";

/** [classe da .tag, texto] (como no painel atual) */
const STATUS: Record<string, [string, string]> = {
  ok: ["verde", "ok"],
  not_calculated: ["", "não calculado"],
  day_off: ["azul", "folga"],
  holiday: ["azul", "feriado"],
  vacation: ["azul", "férias"],
  leave: ["azul", "afastamento"],
  dismissed: ["", "desligado"],
  absence: ["vermelho", "falta"],
  alert: ["laranja", "pendência"],
};

export function DailyRow({
  x,
  checked,
  onToggle,
  inclusion,
  onInclusion,
  onInclude,
  onPunch,
  onExcuse,
  onRecalculate,
}: {
  x: DailyItem;
  checked: boolean;
  onToggle: (checked: boolean) => void;
  inclusion: string | undefined;
  onInclusion: (v: string) => void;
  onInclude: () => void;
  onPunch: (m: DailyPunch) => void;
  onExcuse: () => void;
  onRecalculate: () => void;
}) {
  const d = x.day;
  if (!d)
    return (
      <tr>
        <td />
        <td>
          <b>{x.name}</b>
        </td>
        <td colSpan={5} className="pd-erro">
          {x.error || "sem dados"}
        </td>
      </tr>
    );
  const st = STATUS[d.status] ?? ["", d.status];
  return (
    <tr className={isPending(d) ? "pend" : ""}>
      <td>
        <input type="checkbox" checked={checked} onChange={(e) => onToggle(e.target.checked)} />
      </td>
      <td>
        <b>{x.name}</b>
        <small>
          {x.badge}
          {x.department ? " · " + x.department : ""}
          {x.alreadyClosed ? (
            <>
              {" "}
              · <span className="tag">período fechado</span>
            </>
          ) : null}
        </small>
      </td>
      <td>
        {d.workday}
        {d.activity && String(d.activity) !== "1" ? <small>{d.activityName}</small> : null}
      </td>
      <td className="pd-bat">
        {d.punches.map((m) => (
          <button
            key={m.id + m.time + m.type}
            type="button"
            className={"pd-chip t-" + m.type}
            title={
              m.type === "O"
                ? "Relógio " + (m.clock ?? "")
                : m.type === "I"
                  ? "Incluída"
                  : m.type === "D"
                    ? "Desconsiderada"
                    : "Falta de marcação"
            }
            onClick={() => onPunch(m)}
          >
            {m.type === "F" ? "F.M." : m.time}
            {m.dayOffset > 0 ? <sup>+1</sup> : m.dayOffset < 0 ? <sup>-1</sup> : null}
          </button>
        ))}
        <input
          className="pd-inc"
          placeholder="+ hora"
          inputMode="numeric"
          title="Digite uma ou mais horas (ex.: 0800 1200) e Enter"
          value={inclusion ?? ""}
          onChange={(e) => onInclusion(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") onInclude();
            if (e.key === "Escape") onInclusion("");
          }}
        />
      </td>
      <td className="pd-ev">
        {d.dayEvents.length ? (
          d.dayEvents.map((e, i) => {
            const source = eventSourceLabel(e.source);
            return (
              <span
                key={i}
                className={"pd-evt" + (source ? " o-" + source : "")}
                title={e.description + (source ? ` (${source})` : "")}
              >
                {e.description} <b>{e.total}</b>
              </span>
            );
          })
        ) : (
          <small>—</small>
        )}
      </td>
      <td>
        <span className={"tag" + (st[0] ? " " + st[0] : "")}>{st[1]}</span>
        {d.allowance ? (
          <small>
            abono {d.allowance.total}
            {d.allowance.reason ? " · " + d.allowance.reason : ""}
          </small>
        ) : null}
      </td>
      <td style={{ whiteSpace: "nowrap" }}>
        <button className="btn ghost mini" title="Abonar" onClick={onExcuse}>
          <i className="ti ti-file-certificate" />
        </button>
        <button className="btn ghost mini" title="Recalcular o dia" onClick={onRecalculate}>
          <i className="ti ti-refresh" />
        </button>
      </td>
    </tr>
  );
}
