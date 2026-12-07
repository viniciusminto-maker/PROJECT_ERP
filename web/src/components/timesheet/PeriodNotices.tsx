/* avisos sobre o período mostrado (motor em migração, período fechado ou vencido) */
import { Link } from "react-router";
import { formatDateBr } from "../../utils/format";
import type { Grid } from "../../model/timesheet";

export function PeriodNotices({ grid, start }: { grid: Grid | null; start: string }) {
  const pe = grid?.employee.companyPeriod;
  return (
    <>
      {grid && !grid.engineAvailable ? (
        <div className="tr-aviso-motor">
          <i className="ti ti-info-circle" />
          <span>
            O motor de cálculo ainda está sendo migrado. Os eventos mostrados são os últimos
            calculados pelo sistema anterior; inclusões e trocas ficam gravadas e serão calculadas
            quando o motor for liberado.
          </span>
        </div>
      ) : null}
      {grid && pe?.start && start < pe.start ? (
        <div className="tr-periodo-fechado">
          <i className="ti ti-lock" />
          <span style={{ flex: 1 }}>
            Este período já foi <b>fechado</b> (o período aberto da empresa começa em{" "}
            {formatDateBr(pe.start)}). Se alterar algo aqui, será preciso{" "}
            <b>reabrir o período e fazer um novo fechamento</b>.
          </span>
          <Link className="btn ghost" to="/closure">
            <i className="ti ti-lock-open" /> Abrir período anterior
          </Link>
        </div>
      ) : null}
      {grid && pe?.end && start > pe.end ? (
        <div className="tr-periodo-fechado">
          <i className="ti ti-alert-triangle" />
          <span style={{ flex: 1 }}>
            O período aberto da empresa ainda é{" "}
            <b>
              {formatDateBr(pe.start)} a {formatDateBr(pe.end)}
            </b>{" "}
            (vencido). Mostrando o período atual; feche os períodos pendentes em{" "}
            <b>Rotinas › Fechamento de período</b> ou use <b>Alterar período</b>.
          </span>
          <Link className="btn ghost" to="/closure">
            <i className="ti ti-lock" /> Ir para o fechamento
          </Link>
        </div>
      ) : null}
      {grid?.alreadyClosed ? (
        <div className="tr-aviso-fechado">
          <i className="ti ti-lock" />
          <span>
            <b>Período já fechado</b> — aberto só para consulta. Se alterar alguma coisa, será
            preciso fazer um <b>novo fechamento</b> (ele substitui o anterior e refaz a
            transferência do banco de horas).
          </span>
        </div>
      ) : null}
    </>
  );
}
