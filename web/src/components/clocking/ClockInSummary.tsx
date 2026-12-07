/* resumo dos últimos 8 dias de quem acabou de bater o ponto (clique abre o tratamento daquele dia) */
import { useEffect, useState } from "react";
import { Link } from "react-router";
import { clockingService } from "../../service/clocking";
import { Notice } from "../common/Notice";
import { errorText } from "../../utils/format";
import { NONE, hm } from "../../utils/clocking/clockIn";
import type { Day } from "../../model/clocking";

export function Summary({ employeeId }: { employeeId: number | null }) {
  const [r, setR] = useState<{ k: string; items?: Day[]; error?: string } | null>(null);
  const [n, setN] = useState(0);
  const k = `${employeeId}|${n}`;
  useEffect(() => {
    if (employeeId === null) return;
    let alive = true;
    clockingService
      .days(employeeId, 8)

      .then((x) => alive && setR({ k, items: Array.isArray(x) ? x : [] }))
      .catch((e: unknown) => alive && setR({ k, error: errorText(e) }));
    return () => {
      alive = false;
    };
  }, [employeeId, k]);
  const current = r?.k === k ? r : null;
  const update = () => setN((x) => x + 1);
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-calendar-stats" /> Resumo dos últimos dias
        {employeeId !== null ? (
          <span
            className="h3-action"
            role="button"
            tabIndex={0}
            onClick={update}
            onKeyDown={(e) => {
              if (e.key === "Enter" || e.key === " ") update();
            }}
          >
            ↻ Atualizar
          </span>
        ) : null}
      </h3>
      <div className="resumo-head">
        <div className="rh-dia">Dia</div>
        <div className="rh-info">Resumo</div>
        <div className="rh-horas">Horas</div>
      </div>
      <div className="resumo-list">
        {employeeId === null ? (
          <div className="empty-state">
            O resumo dos últimos dias aparece aqui depois do primeiro ponto registrado.
          </div>
        ) : current?.error ? (
          <Notice text={current.error} />
        ) : !current?.items ? (
          <div className="empty-state">Carregando…</div>
        ) : !current.items.length ? (
          <div className="empty-state">Nenhum ponto registrado</div>
        ) : (
          current.items.map((d) => {
            const dt = new Date(d.date + "T00:00:00");
            const balance = d.hours?.balanceMinutes ?? 0;
            const cssClass = balance > 0 ? " pos" : balance < 0 ? " neg" : "";
            return (
              <Link
                key={d.date}
                to="/timesheet"
                state={{ pk: employeeId, start: d.date, end: d.date }}
                className="resumo-item"
                style={{ color: "inherit", textDecoration: "none" }}
              >
                <div className="ri-dia">
                  <div className="ri-dow">{NONE[dt.getDay()]}</div>
                  <div className="ri-data">
                    {dt.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" })}
                  </div>
                </div>
                <div className="ri-info">
                  {d.punchCount > 0 ? (
                    <span className="chip azul">
                      <i className="ti ti-clock" /> {d.punchCount} marc
                    </span>
                  ) : null}
                  {d.hasAllowance ? (
                    <span className="chip amarelo">
                      <i className="ti ti-file-check" /> abono
                    </span>
                  ) : null}
                  {d.rollover ? (
                    <span className="chip neutro">
                      <i className="ti ti-moon" /> virada
                    </span>
                  ) : null}
                  {!d.punchCount && !d.hasAllowance ? (
                    <span className="chip vermelho">
                      <i className="ti ti-alert-triangle" /> sem ponto
                    </span>
                  ) : null}
                </div>
                <div className="ri-horas">
                  <div className="ri-total">{hm(d.hours?.workedMinutes ?? 0)}</div>
                  <div className={"ri-saldo" + cssClass}>
                    {balance >= 0 ? "+" : ""}
                    {hm(balance)}
                  </div>
                </div>
              </Link>
            );
          })
        )}
      </div>
    </div>
  );
}
