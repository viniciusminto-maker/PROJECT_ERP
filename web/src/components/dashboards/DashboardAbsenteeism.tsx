import type { Row } from "../../utils/reports/formats";
import {
  hm,
  pct,
  pctS,
  losses,
  filteredPersons,
  type DashboardFilters,
} from "../../utils/dashboards/data";
import { HorizontalBars, CsvButton, Card, Kpi, LineChart, Donut } from "./Charts";
import {
  NONE,
  ABSENCE_COLOR,
  GROUP_LABEL,
  hN,
  type DashboardProps,
} from "../../utils/dashboards/dashboard";

export function Absenteeism({
  C,
  state,
  F,
  label,
  click,
  setAfast: setLeave,
}: DashboardProps & { F: DashboardFilters; setAfast: (v: boolean) => void }) {
  const { perd: loss, prev } = losses(C.tot.v, state.includeLeave);
  const rate = pct(loss, prev);
  const items = [...C.grupos]
    .map(([k, g]) => {
      const x = losses(g.v, state.includeLeave);
      return {
        chave: k,
        rot: label(k),
        v: { taxa: pct(x.perd, x.prev), perd: x.perd },
        prev: x.prev,
      };
    })
    .filter((i) => i.prev > 0)
    .sort((a, b) => b.v.taxa - a.v.taxa);
  const absence = [...C.tot.porAus]
    .filter(([k]) => state.includeLeave || k !== "Afastamentos/atestados")
    .sort((a, b) => b[1] - a[1]);
  const absenceCol = Object.keys(ABSENCE_COLOR).filter(
    (k) => state.includeLeave || k !== "Afastamentos/atestados",
  );
  const top = [...C.porPessoa]
    .map(([pk, P]) => {
      const x = losses(P.v, state.includeLeave);
      return {
        pk,
        nome: F.employees.find((y) => y.id === pk)?.name ?? String(pk),
        p: x.perd,
        pv: x.prev,
        aus: P.aus,
      };
    })
    .filter((x) => x.p > 0)
    .sort((a, b) => b.p - a.p);
  const week = C.semana.map((s, i) => ({
    chave: i,
    rot: NONE[i] ?? "",
    v: { taxa: pct(s.perd, s.prev) },
  }));
  const band: [string, string] =
    rate <= 2 ? ["Bom", "#10b981"] : rate <= 4 ? ["Atenção", "#f59e0b"] : ["Alto", "#ef4444"];
  const nFilter = filteredPersons(F, state).length;
  const rateSeries = [{ k: "taxa", nome: "Taxa", cor: "#ef4444" }];
  const csv = (): Row[] => [
    ["Colaborador", "Horas perdidas", "Taxa", ...absenceCol],
    ...top
      .slice(0, 100)
      .map(
        (x): Row => [
          x.nome,
          hm(x.p),
          pctS(pct(x.p, x.pv)),
          ...absenceCol.map((k) => (x.aus[k] ? hm(x.aus[k]) : "")),
        ],
      ),
  ];
  return (
    <>
      <div className="db-opc">
        <label>
          <input
            type="checkbox"
            checked={state.includeLeave}
            onChange={(e) => setLeave(e.target.checked)}
          />{" "}
          Contar afastamentos e atestados como ausência
        </label>
        <small>
          Taxa = horas perdidas ÷ horas previstas (normais trabalhadas + ausências
          {state.includeLeave ? "" : " + afastamentos"}). Férias não entram.
        </small>
      </div>
      <div className="db-kpis">
        <Kpi
          t="Taxa de absenteísmo"
          v={pctS(rate)}
          s={
            <>
              <b style={{ color: band[1] }}>{band[0]}</b> · referência de mercado: até 2–3%
            </>
          }
          color={band[1]}
        />
        <Kpi t="Horas perdidas" v={hm(loss)} s={`de ${hN(prev)} previstas`} color="#ef4444" />
        <Kpi
          t="Dias de falta"
          v={String(C.tot.diasFalta)}
          s="dias com evento de falta"
          color="#dc2626"
        />
        <Kpi
          t="Colaboradores com ausência"
          v={String(C.tot.pessoasAus.size)}
          s={`${pctS(pct(C.tot.pessoasAus.size, nFilter))} do filtro`}
          color="#f97316"
        />
        <Kpi
          t="Afastamentos/atestados"
          v={hm(C.tot.v.leave)}
          s={state.includeLeave ? "incluídos na taxa" : "fora da taxa"}
          color="#f59e0b"
        />
      </div>
      <div className="db-grade">
        <Card title="Composição das ausências">
          <Donut
            items={absence.map(([k, m]) => ({ rot: k, v: m, cor: ABSENCE_COLOR[k] ?? "#a3a3a3" }))}
            fmt={hm}
          />
        </Card>
        <Card title="Taxa por dia da semana">
          <HorizontalBars
            items={week}
            series={rateSeries}
            fmt={pctS}
            total={(i) => pctS(i.v.taxa ?? 0)}
          />
        </Card>
        <Card wide title="Taxa diária">
          <LineChart
            days={C.dias}
            series={[{ k: "taxa", nome: "Taxa de absenteísmo (%)", cor: "#ef4444" }]}
            fmt={(x) => x.toFixed(1) + "%"}
          />
        </Card>
        <Card
          wide
          title={
            <>
              Taxa por {GROUP_LABEL[state.group]}
              {click ? <small>clique para detalhar</small> : null}
            </>
          }
        >
          <HorizontalBars
            items={items.slice(0, 25)}
            series={rateSeries}
            fmt={pctS}
            onItemClick={click}
            total={(i) => (
              <>
                {pctS(i.v.taxa ?? 0)} <small>{hm(i.v.perd)}</small>
              </>
            )}
          />
        </Card>
        <Card
          wide
          title={
            <>
              Colaboradores com mais ausência{" "}
              <CsvButton rows={csv} name="absenteismo_colaboradores" />
            </>
          }
        >
          <div className="db-tab">
            <table>
              <thead>
                <tr>
                  <th className="esq">Colaborador</th>
                  <th>Horas perdidas</th>
                  <th>Taxa</th>
                  {absenceCol.map((k) => (
                    <th key={k}>{k}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {top.length ? (
                  top.slice(0, 100).map((x) => (
                    <tr key={x.pk}>
                      <td className="esq">{x.nome}</td>
                      <td className="neg">{hm(x.p)}</td>
                      <td>{pctS(pct(x.p, x.pv))}</td>
                      {absenceCol.map((k) => (
                        <td key={k}>{x.aus[k] ? hm(x.aus[k]) : ""}</td>
                      ))}
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={3 + absenceCol.length} className="esq">
                      Nenhuma ausência no período.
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
