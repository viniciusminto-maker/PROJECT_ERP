import type { Row } from "../../utils/reports/formats";
import { hm, pct, pctS } from "../../utils/dashboards/data";
import { HorizontalBars, CsvButton, Card, Kpi, LineChart, Donut } from "./Charts";
import {
  COLOR,
  GROUP_LABEL,
  NAME,
  PALETTE,
  hN,
  rs,
  upper,
  type DashboardProps,
} from "../../utils/dashboards/dashboard";

export function General({ C, state, label, click }: DashboardProps) {
  const v = C.tot.v,
    r = C.tot.r,
    n = v.normal ?? 0;
  const positiveSum = (v.overtime ?? 0) + (v.night ?? 0) + (v.credit ?? 0),
    neg = v.negative ?? 0;
  const items = [...C.grupos]
    .map(([k, g]) => ({ chave: k, rot: label(k), v: g.v, r: g.r, n: g.pessoas.size }))
    .sort(
      (a, b) =>
        (b.v.overtime ?? 0) + (b.v.negative ?? 0) - ((a.v.overtime ?? 0) + (a.v.negative ?? 0)),
    );
  const byEv = [...C.tot.porEvento]
    .flatMap(([id, m]) => {
      const e = C.ev.get(id);
      return e && ["overtime", "night", "credit", "negative"].includes(e.cssClass)
        ? [{ e, m }]
        : [];
    })
    .sort((a, b) => b.m - a.m);
  const overtimeEvent = byEv.map((x, i) => ({
    rot: x.e.description,
    v: x.m,
    cor:
      x.e.cssClass === "negative"
        ? (["#ef4444", "#f97316", "#eab308", "#b91c1c", "#fb7185"][i % 5] ?? "#ef4444")
        : x.e.cssClass === "credit"
          ? "#10b981"
          : x.e.cssClass === "night"
            ? "#7c3aed"
            : (PALETTE[i % PALETTE.length] ?? "#2563eb"),
  }));
  const series = ["overtime", "night", "credit", "negative"].map((k) => ({
    k,
    nome: NAME[k] ?? k,
    cor: COLOR[k] ?? "#999",
  }));
  const g = upper(GROUP_LABEL[state.group]);
  const csv = (): Row[] => [
    [
      g,
      "Pessoas",
      "Normais",
      "Hora extra",
      "% HE",
      "Noturno",
      "Crédito BH",
      "Negativos",
      "% Neg.",
      "HE R$ (est.)",
      "Neg. R$ (est.)",
    ],
    ...items.map(
      (i): Row => [
        i.rot,
        i.n,
        hm(i.v.normal),
        hm(i.v.overtime),
        pctS(pct(i.v.overtime ?? 0, i.v.normal ?? 0)),
        hm(i.v.night),
        hm(i.v.credit),
        hm(i.v.negative),
        pctS(pct(i.v.negative ?? 0, i.v.normal ?? 0)),
        rs(i.r.overtime),
        rs(i.r.negative),
      ],
    ),
  ];
  return (
    <>
      <div className="db-kpis">
        <Kpi
          t="Horas normais"
          v={hN(n)}
          s={`${C.porPessoa.size} colaborador(es) com lançamentos`}
          color={COLOR.normal ?? ""}
        />
        <Kpi
          t="Hora extra"
          v={hm(v.overtime)}
          s={`${pctS(pct(v.overtime ?? 0, n))} das normais · ${C.tot.pessoasHE.size} pessoa(s) · ${rs(r.overtime)}`}
          color={COLOR.overtime ?? ""}
          hint="Valor estimado: salário ÷ base de horas × horas × fator do evento"
        />
        <Kpi
          t="Adicional noturno"
          v={hm(v.night)}
          s={`${pctS(pct(v.night ?? 0, n))} das normais`}
          color={COLOR.night ?? ""}
        />
        <Kpi
          t="Crédito banco de horas"
          v={hm(v.credit)}
          s="horas que foram para o banco"
          color={COLOR.credit ?? ""}
        />
        <Kpi
          t="Positivos"
          v={hm(positiveSum)}
          s="HE + noturno + crédito BH"
          color={COLOR.credit ?? ""}
        />
        <Kpi
          t="Negativos"
          v={hm(neg)}
          s={`${pctS(pct(neg, n))} das normais · ${rs(r.negative)}`}
          color={COLOR.negative ?? ""}
          hint="Faltas, atrasos, saídas e débitos de banco"
        />
        <Kpi
          t="Saldo positivos − negativos"
          v={hm(positiveSum - neg)}
          s={
            positiveSum - neg >= 0
              ? "mais horas a favor do colaborador"
              : "mais horas devidas pelo colaborador"
          }
          color={(positiveSum - neg >= 0 ? COLOR.credit : COLOR.negative) ?? ""}
        />
      </div>
      <div className="db-grade">
        <Card
          wide
          title={
            <>
              Positivos × negativos por {GROUP_LABEL[state.group]}
              {click ? <small>clique para detalhar</small> : null}
            </>
          }
        >
          <HorizontalBars
            items={items.slice(0, 25)}
            series={series}
            fmt={hm}
            onItemClick={click}
            total={(i) => (
              <>
                <span style={{ color: COLOR.overtime }}>
                  {hm((i.v.overtime ?? 0) + (i.v.night ?? 0) + (i.v.credit ?? 0))}
                </span>{" "}
                / <span style={{ color: COLOR.negative }}>{hm(i.v.negative)}</span>
              </>
            )}
          />
          <div className="db-leg">
            {series.map((s) => (
              <span key={s.k}>
                <i style={{ background: s.cor }} />
                {s.nome}
              </span>
            ))}
          </div>
          {items.length > 25 ? (
            <small className="db-nota">
              Mostrando os 25 maiores de {items.length}. A tabela abaixo tem todos.
            </small>
          ) : null}
        </Card>
        <Card title="Positivos e negativos por evento">
          <Donut items={overtimeEvent} fmt={hm} />
        </Card>
        <Card wide title="Evolução diária">
          <LineChart days={C.dias} series={series.filter((s) => s.k !== "credit")} fmt={hm} />
        </Card>
        <Card
          wide
          title={
            <>
              Índices por {GROUP_LABEL[state.group]}{" "}
              <CsvButton rows={csv} name={`painel_${GROUP_LABEL[state.group]}`} />
            </>
          }
        >
          <div className="db-tab">
            <table>
              <thead>
                <tr>
                  <th className="esq">{g}</th>
                  <th>Pessoas</th>
                  <th>Normais</th>
                  <th>Hora extra</th>
                  <th>% HE</th>
                  <th>Noturno</th>
                  <th>Crédito BH</th>
                  <th>Negativos</th>
                  <th>% Neg.</th>
                  <th>HE R$ (est.)</th>
                  <th>Neg. R$ (est.)</th>
                </tr>
              </thead>
              <tbody>
                {items.length ? (
                  items.map((i) => (
                    <tr
                      key={i.chave}
                      className={click ? "clic lin" : ""}
                      onClick={click ? () => click(i.chave) : undefined}
                    >
                      <td className="esq">{i.rot}</td>
                      <td>{i.n}</td>
                      <td>{hm(i.v.normal)}</td>
                      <td>{hm(i.v.overtime)}</td>
                      <td>{pctS(pct(i.v.overtime ?? 0, i.v.normal ?? 0))}</td>
                      <td>{hm(i.v.night)}</td>
                      <td>{hm(i.v.credit)}</td>
                      <td className="neg">{hm(i.v.negative)}</td>
                      <td>{pctS(pct(i.v.negative ?? 0, i.v.normal ?? 0))}</td>
                      <td>{rs(i.r.overtime)}</td>
                      <td>{rs(i.r.negative)}</td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={11} className="esq">
                      Sem dados.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </Card>
      </div>
    </>
  );
}
