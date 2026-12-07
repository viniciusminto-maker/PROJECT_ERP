/* ================= relatórios ================= */
import type { ReactNode } from "react";
import {
  groupBy,
  br,
  csvHourBank,
  csvTimeCard,
  csvClosure,
  csvOccurrences,
  csvTotalizer,
  slug,
  totalValue,
  type Row,
} from "../../utils/reports/formats";
import type {
  ClosureReportDTO,
  HourBankReportDTO,
  OccurrencesReportDTO,
  TimeCardReportDTO,
  TotalsReportDTO,
} from "../../model/reports";
import { PayrollTimeCard } from "./PayrollTimeCard";
import type { ReportType } from "../../utils/reports/reportConfig";

/** monta o relatório na tela a partir da resposta da API (contrato novo; o fechamento responde um array) */
export function build(
  type: ReportType,
  j: unknown,
  opts: { subtotals: boolean },
): { content: ReactNode; csv: Row[] | null } {
  const res = (j ?? {}) as { period?: { start?: string; end?: string } | null };
  const period = (Array.isArray(j) ? null : res.period) ?? {};
  if (type === "timeCard") {
    const l = (j as TimeCardReportDTO).timeCards ?? [];
    return {
      content: l.length ? (
        l.map((e, i) => <PayrollTimeCard key={i} e={e} period={period} />)
      ) : (
        <div className="vazio">Nenhum dado.</div>
      ),
      csv: csvTimeCard(l),
    };
  }
  if (type === "closure") {
    const l = Array.isArray(j) ? (j as ClosureReportDTO[]) : [];
    return {
      content: (
        <>
          <h3 className="titulo">FECHAMENTO</h3>
          {l.length ? (
            l.map((p, i) => {
              const ev = p.events.filter((e) => e.value);
              return (
                <table key={i}>
                  <tbody>
                    <tr>
                      <th className="grupo-tit" colSpan={3}>
                        {p.name} — crachá {p.badge} · {p.jobTitle} · {p.department} · {p.status}
                        <span style={{ float: "right", fontWeight: 400 }}>
                          {p.company} · {br(p.period?.start)} a {br(p.period?.end)}
                        </span>
                      </th>
                    </tr>
                    {ev.length ? (
                      ev.map((e, k) => (
                        <tr key={k}>
                          <td style={{ width: 70 }}>{e.code}</td>
                          <td className="esq">{e.description}</td>
                          <td style={{ width: 90 }}>
                            <b>{e.display}</b>
                          </td>
                        </tr>
                      ))
                    ) : (
                      <tr>
                        <td colSpan={3}>Sem eventos com valor no período.</td>
                      </tr>
                    )}
                  </tbody>
                </table>
              );
            })
          ) : (
            <div className="vazio">
              Nenhum fechamento encontrado para o período. Verifique se o período já foi fechado.
            </div>
          )}
        </>
      ),
      csv: csvClosure(l),
    };
  }
  if (type === "occurrences") {
    const l = (j as OccurrencesReportDTO).occurrences ?? [];
    const counter = groupBy(l, (o) => o.type);
    return {
      content: (
        <>
          <h3 className="titulo">
            OCORRÊNCIAS — {br(period.start)} a {br(period.end)}
          </h3>
          <div className="resumo">
            {counter.length ? (
              counter.map(([t, g]) => (
                <div key={t}>
                  <span>{t}</span>
                  <b>{g.length}</b>
                </div>
              ))
            ) : (
              <div>Nenhuma ocorrência.</div>
            )}
          </div>
          <table>
            <thead>
              <tr>
                <th>Data</th>
                <th>Dia</th>
                <th>Crachá</th>
                <th className="esq">Nome</th>
                <th className="esq">Departamento</th>
                <th className="esq">Ocorrência</th>
                <th>Horas</th>
              </tr>
            </thead>
            <tbody>
              {l.map((o, i) => (
                <tr key={i}>
                  <td>{o.date}</td>
                  <td>{o.weekday}</td>
                  <td>{o.badge}</td>
                  <td className="esq">{o.name}</td>
                  <td className="esq">{o.department}</td>
                  <td className="esq">
                    <span className={"rp-tag t-" + slug(o.type)}>{o.type}</span>
                  </td>
                  <td>{o.hours ?? ""}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      ),
      csv: csvOccurrences(l),
    };
  }
  if (type === "hourBank") {
    const l = (j as HourBankReportDTO).rows ?? [];
    const cls = (x: string) =>
      String(x).startsWith("-") ? "neg" : x && x !== "00:00" ? "pos" : "";
    return {
      content: (
        <>
          <h3 className="titulo">
            BANCO DE HORAS — {br(period.start)} a {br(period.end)}
          </h3>
          <table>
            <thead>
              <tr>
                <th className="esq">Empresa</th>
                <th>Crachá</th>
                <th className="esq">Nome</th>
                <th className="esq">Departamento</th>
                <th>Saldo anterior</th>
                <th>Créditos</th>
                <th>Débitos</th>
                <th>Saldo atual</th>
              </tr>
            </thead>
            <tbody>
              {l.length ? (
                l.map((x, i) => (
                  <tr key={i}>
                    <td className="esq">{x.company}</td>
                    <td>{x.badge}</td>
                    <td className="esq">{x.name}</td>
                    <td className="esq">{x.department}</td>
                    <td className={cls(x.previousBalance)}>{x.previousBalance}</td>
                    <td className="pos">{x.credit}</td>
                    <td className="neg">{x.debit}</td>
                    <td className={cls(x.currentBalance)}>
                      <b>{x.currentBalance}</b>
                    </td>
                  </tr>
                ))
              ) : (
                <tr>
                  <td colSpan={8}>Nenhum colaborador com banco de horas.</td>
                </tr>
              )}
            </tbody>
          </table>
        </>
      ),
      csv: csvHourBank(l),
    };
  }
  // totalizador
  const ev = (j as TotalsReportDTO).events ?? [];
  const l = (j as TotalsReportDTO).rows ?? [];
  type TotalRow = (typeof l)[number];
  const sum = (g: TotalRow[]) => ev.map((e) => g.reduce((s, p) => s + (p.values[e.id] || 0), 0));
  const totalRow = (caption: string, g: TotalRow[], k: string) => (
    <tr className="sub" key={k}>
      <td colSpan={3} className="esq">
        <b>{caption}</b> <small>({g.length})</small>
      </td>
      {sum(g).map((x, i) => (
        <td key={i}>
          <b>{ev[i] ? totalValue(ev[i], x) : ""}</b>
        </td>
      ))}
    </tr>
  );
  const bodyText: ReactNode[] = [];
  const byCompany = groupBy(l, (p) => p.company ?? "");
  for (const [company, companyRows] of byCompany) {
    bodyText.push(
      <tr key={"e" + company}>
        <td className="grupo-tit" colSpan={3 + ev.length}>
          {company}
        </td>
      </tr>,
    );
    for (const [dept, deptRows] of groupBy(companyRows, (p) => p.department ?? "")) {
      deptRows.forEach((p, i) =>
        bodyText.push(
          <tr key={`${company}|${dept}|${p.badge ?? ""}|${i}`}>
            <td>{p.badge}</td>
            <td className="esq">{p.name}</td>
            <td className="esq">{dept}</td>
            {ev.map((e) => (
              <td key={e.id}>{p.values[e.id] ? totalValue(e, p.values[e.id] ?? 0) : ""}</td>
            ))}
          </tr>,
        ),
      );
      if (opts.subtotals)
        bodyText.push(
          totalRow("Subtotal " + (dept || "(sem departamento)"), deptRows, `s${company}|${dept}`),
        );
    }
    bodyText.push(totalRow("Total " + company, companyRows, "t" + company));
  }
  if (byCompany.length > 1) bodyText.push(totalRow("TOTAL GERAL", l, "geral"));
  return {
    content: (
      <>
        <h3 className="titulo">
          TOTALIZADOR ACUMULADO — {br(period.start)} a {br(period.end)}
        </h3>
        <table>
          <thead>
            <tr>
              <th>Crachá</th>
              <th className="esq">Nome</th>
              <th className="esq">Departamento</th>
              {ev.map((e) => (
                <th key={e.id} title={e.description}>
                  {e.code}
                  <br />
                  {e.description}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {bodyText.length ? (
              bodyText
            ) : (
              <tr>
                <td colSpan={3 + ev.length}>Nenhum valor para os eventos escolhidos no período.</td>
              </tr>
            )}
          </tbody>
        </table>
      </>
    ),
    csv: csvTotalizer(ev, l),
  };
}
