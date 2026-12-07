import type { ReactNode } from "react";
import { br, fmtDoc, hhmmNum, visiblePunches, type TimeCard } from "../../utils/reports/formats";
import { STATUS_CSS } from "../../constants/timesheet";
import type { Status } from "../../model/timesheet";

const BAND: Partial<Record<Status, string>> = {
  day_off: "FOLGA / DSR",
  holiday: "FERIADO",
  vacation: "FÉRIAS",
  leave: "AFASTAMENTO",
  dismissed: "DESLIGADO",
  absence: "FALTA",
};
export function PayrollTimeCard({
  e,
  period,
}: {
  e: TimeCard;
  period: { start?: string; end?: string };
}) {
  const c = e.header;
  const s = (k: keyof TimeCard["header"]) => String(c[k] ?? "");
  const info = (caption: string, val: ReactNode, cl = "") => (
    <div className={cl}>
      <small>{caption}</small>
      <b>{val || "—"}</b>
    </div>
  );
  const tot = e.columns.map((x, i) => [x, e.totals[i]] as const).filter(([, t]) => t);
  return (
    <div className="folha">
      <div className="rp-topo">
        <div className="rp-marca">
          <b>ESPELHO DE PONTO</b>
          <span>
            {br(period.start)} a {br(period.end)}
          </span>
        </div>
        <div className="rp-emp">
          <b>{s("company")}</b>
          <span>
            {s("documentType") || "CNPJ"} {fmtDoc(c.cnpj)}
            {c.cei ? " · CEI/CAEPF/CNO " + s("cei") : ""}
          </span>
          {c.address ? <span>{s("address")}</span> : null}
        </div>
      </div>
      <div className="rp-info">
        {info("Colaborador", s("name"), "g2 nome")}
        {info("Crachá / Folha", `${s("badge")} / ${s("payrollCode")}`)}
        {info("Admissão", br(s("admissionDate")))}
        {info("CPF", fmtDoc(c.cpf))}
        {info("PIS", s("pis"))}
        {info("Departamento", s("department"))}
        {info("Cargo", s("jobTitle") + (c.category ? " · " + s("category") : ""))}
        {info("Horário", s("schedule"), "g4")}
      </div>
      <table>
        <thead>
          <tr>
            <th>Data</th>
            <th className="esq">Dia</th>
            <th>Jornada</th>
            <th>1ª E</th>
            <th>1ª S</th>
            <th>2ª E</th>
            <th>2ª S</th>
            <th>3ª E</th>
            <th>3ª S</th>
            {e.columns.map((x, i) => (
              <th key={i}>{x}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {e.days.map((d, i) => {
            const m = visiblePunches(d);
            const validOnes = m.filter((x) => x.type === "O" || x.type === "I");
            const isExcused = !!d.allowance && !validOnes.length;
            const band = d.status ? BAND[d.status] : undefined;
            const cls = [
              d.weekdayIndex === 0 || d.weekdayIndex === 6 ? "fds" : "",
              d.status && !isExcused ? "st-" + (STATUS_CSS[d.status] ?? d.status) : "",
              d.allowance ? "abon" : "",
            ]
              .filter(Boolean)
              .join(" ");
            return (
              <tr key={i} className={cls}>
                <td>
                  <b>{br(d.date).slice(0, 5)}</b>
                </td>
                <td className="esq">{String(d.weekday ?? "").slice(0, 3)}</td>
                <td>{d.workday}</td>
                {isExcused ? (
                  <td colSpan={6} className="faixa">
                    ABONADO{d.allowance?.reason ? " — " + d.allowance.reason : ""}
                  </td>
                ) : band && !validOnes.length ? (
                  <td colSpan={6} className="faixa">
                    {band}
                  </td>
                ) : (
                  Array.from({ length: 6 }, (_, k) => {
                    const x = m[k];
                    return (
                      <td key={k} className={x?.type === "F" ? "fm" : x?.type === "I" ? "inc" : ""}>
                        {x ? (x.type === "F" ? "F.M." : x.time + (x.type === "I" ? "*" : "")) : ""}
                      </td>
                    );
                  })
                )}
                {d.columnTotals.map((x, k) => (
                  <td key={"e" + k}>{x || ""}</td>
                ))}
              </tr>
            );
          })}
        </tbody>
        <tfoot>
          <tr>
            <th colSpan={9} className="esq">
              Totais do período
            </th>
            {e.totals.map((t, i) => (
              <th key={i}>{t || ""}</th>
            ))}
          </tr>
        </tfoot>
      </table>
      <div className="rp-leg">
        <span>
          <i style={{ background: "#fdecec" }} />
          Falta
        </span>
        <span>
          <i style={{ background: "#eef4ff" }} />
          Feriado
        </span>
        <span>
          <i style={{ background: "#e8f8f4" }} />
          Férias
        </span>
        <span>
          <i style={{ background: "#fff6e5" }} />
          Afastamento
        </span>
        <span>
          <i style={{ background: "#f0fdf4" }} />
          Abonado
        </span>
        <span>
          <i style={{ background: "#f1f4f9" }} />
          Fim de semana
        </span>
        <span>
          <b style={{ color: "#2563eb" }}>08:00*</b> batida incluída
        </span>
        <span>
          <b style={{ color: "#dc2626" }}>F.M.</b> falta de marcação
        </span>
      </div>
      {tot.length ? (
        <>
          <div className="rp-sec">Totais</div>
          <div className="resumo">
            {tot.map(([nn, t], i) => (
              <div key={i}>
                <span>{nn}</span>
                <b>{t}</b>
              </div>
            ))}
          </div>
        </>
      ) : null}
      {e.otherTotals.length ? (
        <div className="resumo">
          {e.otherTotals.map((o, i) => (
            <div key={i}>
              <span>{o.description}</span>
              <b>{o.total}</b>
            </div>
          ))}
        </div>
      ) : null}
      {e.summary.length ? (
        <>
          <div className="rp-sec">Resumo do período</div>
          <div className="resumo">
            {e.summary.map((r, i) => (
              <div key={i}>
                <span>
                  {r.code ?? ""} – {r.description}
                </span>
                <b>{r.type === "V" ? r.value.toFixed(2).replace(".", ",") : hhmmNum(r.value)}</b>
              </div>
            ))}
          </div>
        </>
      ) : null}
      {e.hourBank ? (
        <>
          <div className="rp-sec">Banco de horas</div>
          <div className="resumo bh">
            {(
              [
                ["Saldo anterior", e.hourBank.previous],
                ["Créditos", e.hourBank.credit],
                ["Débitos", e.hourBank.debit],
                ["Saldo atual", e.hourBank.balance],
              ] as const
            ).map(([nn, x]) => (
              <div key={nn}>
                <span>{nn}</span>
                <b className={x < 0 ? "neg" : x > 0 ? "pos" : ""}>{hhmmNum(x)}</b>
              </div>
            ))}
          </div>
        </>
      ) : null}
      {e.justifications.length ? (
        <>
          <div className="rp-sec">Justificativas</div>
          <table>
            <thead>
              <tr>
                <th style={{ width: 90 }}>Data</th>
                <th className="esq">Justificativa</th>
              </tr>
            </thead>
            <tbody>
              {e.justifications.map((x, i) => (
                <tr key={i}>
                  <td>{br(x.date)}</td>
                  <td className="esq">{x.description}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      ) : null}
      <div className="assin">
        <div>
          {s("company")}
          <small>Empregador</small>
        </div>
        <div>
          {s("name")}
          <small>Colaborador</small>
        </div>
      </div>
    </div>
  );
}
