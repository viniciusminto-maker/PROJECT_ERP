import { br, type Row } from "../../utils/reports/formats";
import type { DashboardFilters } from "../../utils/dashboards/data";
import { CsvButton, Card, Kpi } from "./Charts";
import { Nr1Series } from "./Nr1Series";
import type { Nr1Data, Nr1State } from "../../model/nr1";
import {
  isFiniteNumber,
  n1,
  n0,
  hhmm,
  color,
  trend,
  weekday,
  dialogText,
} from "../../utils/dashboards/nr1";

export function Content({
  D,
  F,
  state,
  onPerson,
  onDialog,
}: {
  D: Nr1Data;
  F: DashboardFilters;
  state: Nr1State;
  onPerson: (pk: number) => void;
  onDialog: (j: "24h" | "day") => void;
}) {
  const R = D.summary,
    S = D.series,
    it = D.items;
  const c = R.color || color(R.index);
  const all = it.flatMap((i) =>
    i.days.flatMap((d) =>
      d.readings.map((l) => ({ ...l, name: i.name, personId: i.personId, day: d.day })),
    ),
  );
  const happyOnes = all.filter((l) => (l.smile ?? 0) >= 0.6).length;
  const base = F.employees.filter(
    (p) =>
      !p.dismissed &&
      (!state.companyId || p.companyId === Number(state.companyId)) &&
      (!state.departmentId || p.departmentId === Number(state.departmentId)) &&
      (!state.jobTitleId || p.jobTitleId === Number(state.jobTitleId)),
  ).length;
  const coverage = base ? (it.length / base) * 100 : null;
  const highlights = [...all].sort((a, b) => (a.serenity ?? 0) - (b.serenity ?? 0)).slice(0, 8);
  const worstDay = [...S].sort((a, b) => (a.average ?? 0) - (b.average ?? 0))[0];
  const h24 = state.window === "24h";
  const bandCount = D.bands.map((f) => ({
    ...f,
    n: it.filter((i) => i.band === f.label).length,
  }));
  const csv = (): Row[] => [
    [
      "Colaborador",
      "Empresa",
      "Cargo",
      "Índice NR-1",
      "Faixa",
      "Tendência",
      "Variação",
      "Estabilidade",
      "Dias",
      "Leituras",
    ],
    ...it.map(
      (i): Row => [
        i.name,
        i.companyName ?? "",
        i.jobTitleName ?? "",
        n1(i.index),
        i.band ?? undefined,
        trend(i.trend).txt,
        i.trend?.change ?? "",
        n1(i.stability),
        i.days.length,
        i.totalReadings,
      ],
    ),
  ];
  return (
    <>
      <div className="aviso info">
        <i className="ti ti-shield-heart" />
        <span>
          <b>Indicador de apoio à NR-1.</b> Não é diagnóstico nem instrumento de avaliação
          psicossocial validado: não substitui a avaliação de riscos com participação dos
          trabalhadores e profissional habilitado, e{" "}
          <b>não pode ser usado para punir ou avaliar desempenho</b>. Serve como sinal precoce para
          o SESMT/RH agir antes do adoecimento. A leitura vem da feição no momento do ponto e guarda
          apenas números — nenhuma foto nova é criada por este recurso.
        </span>
      </div>
      <div className="db-opc" style={{ justifyContent: "space-between", flexWrap: "wrap" }}>
        <label style={{ gap: 8 }}>
          <i className="ti ti-eye" /> <b>Vendo agora:</b> {dialogText(D.window)}
        </label>
        <span className="db-atalhos">
          <button className={"btn " + (h24 ? "primary" : "ghost")} onClick={() => onDialog("24h")}>
            <i className="ti ti-clock-24" /> Últimas 24 horas
          </button>
          <button className={"btn " + (h24 ? "ghost" : "primary")} onClick={() => onDialog("day")}>
            <i className="ti ti-calendar" /> Dias do calendário
          </button>
        </span>
      </div>
      <div className="db-kpis">
        <Kpi
          valueColor
          t={h24 ? "Índice NR-1 (últimas 24 h)" : "Índice NR-1 do período"}
          v={n1(R.index) + "%"}
          s={
            <>
              <b style={{ color: c }}>{R.band || "—"}</b> · 100% = padrão calmo e estável
            </>
          }
          color={c}
          hint={R.advice ?? undefined}
        />
        <Kpi
          valueColor
          t="Em observação (alto/muito alto)"
          v={String(R.inObservation)}
          s={`${R.people ? ((R.inObservation / R.people) * 100).toFixed(0) : 0}% dos ${R.people} avaliados`}
          color={R.inObservation ? "#f97316" : "#10b981"}
        />
        <Kpi
          valueColor
          t="Piorando"
          v={String(R.worsening)}
          s={`${R.improving} melhorando · ${R.people - R.worsening - R.improving} estáveis`}
          color={R.worsening ? "#ef4444" : "#10b981"}
          hint="Compara a média dos últimos dias com a dos dias anteriores"
        />
        <Kpi
          valueColor
          t="Estabilidade da equipe"
          v={n1(R.stability) + "%"}
          s="quanto as feições se mantêm iguais entre as leituras"
          color={color(R.stability)}
          hint="Feição firme e neutra entre as leituras soma no índice; feição que pula não soma"
        />
        <Kpi
          valueColor
          t="Feições felizes"
          v={String(happyOnes)}
          s="leituras com sorriso somando no índice (>= 60% de sorriso)"
          color={happyOnes ? "#10b981" : "#94a3b8"}
        />
        <Kpi
          valueColor
          t="Leituras na janela"
          v={n0(R.readings)}
          s={`${R.people} colaborador(es) · último dia ${br(R.lastDay)}`}
          color="#7deee6"
        />
        <Kpi
          valueColor
          t="Cobertura"
          v={coverage === null ? "—" : coverage.toFixed(0) + "%"}
          s={base ? `${it.length} de ${base} colaboradores do filtro` : "colaboradores com leitura"}
          color={coverage !== null && coverage >= 70 ? "#10b981" : "#f59e0b"}
          hint="Quanto maior, mais representativo é o índice do grupo"
        />
      </div>
      <div className="db-grade">
        <Card wide title={`Índice NR-1 por ${h24 ? "leitura (24 h)" : "dia"}`}>
          <Nr1Series series={S} time={h24} />
        </Card>
        <Card title="Faixas de risco">
          {it.length ? (
            <div className="db-barras">
              {bandCount.map((f) => (
                <div key={f.label} className="lin">
                  <div className="rot">{f.label}</div>
                  <div className="bar">
                    <div className="trilho">
                      <span
                        style={{ width: (f.n / it.length) * 100 + "%", background: f.color }}
                        title={`${f.label}: ${f.n} de ${it.length}`}
                      />
                    </div>
                  </div>
                  <div className="val">
                    <b>{f.n}</b> <small>{((f.n / it.length) * 100).toFixed(0)}%</small>
                  </div>
                </div>
              ))}
              <small className="db-nota">{bandCount[0]?.advice}</small>
            </div>
          ) : (
            <div className="db-vazio">Sem colaboradores com leitura.</div>
          )}
        </Card>
        <Card
          wide
          title={
            <>
              Quem precisa de olhar primeiro <CsvButton rows={csv} name="nr1_colaboradores" />
            </>
          }
        >
          <div className="db-tab">
            <table>
              <thead>
                <tr>
                  <th className="esq">Colaborador</th>
                  <th>Índice</th>
                  <th>Faixa</th>
                  <th>Tendência</th>
                  <th>Estabilidade</th>
                  <th>Dias</th>
                  <th>Leituras</th>
                </tr>
              </thead>
              <tbody>
                {it.length ? (
                  it.slice(0, 15).map((i) => {
                    const t = trend(i.trend);
                    const bandColor = i.color ?? undefined;
                    return (
                      <tr key={i.personId} className="clic" onClick={() => onPerson(i.personId)}>
                        <td className="esq">
                          {i.name}
                          {i.dismissed ? <small> (desligado)</small> : null}
                          <br />
                          <small>
                            {i.companyName}
                            {i.jobTitleName ? " · " + i.jobTitleName : ""}
                          </small>
                        </td>
                        <td>
                          <b style={{ color: bandColor }}>{n1(i.index)}%</b>
                        </td>
                        <td>
                          <span style={{ color: bandColor }}>{i.band}</span>
                        </td>
                        <td>
                          <span style={{ color: t.cor }}>
                            {t.ico} {t.txt}
                          </span>
                          {isFiniteNumber(i.trend?.change) ? (
                            <small>
                              {" "}
                              {i.trend.change > 0 ? "+" : ""}
                              {n1(i.trend.change)}
                            </small>
                          ) : null}
                        </td>
                        <td>{n1(i.stability)}%</td>
                        <td>{i.days.length}</td>
                        <td>{i.totalReadings}</td>
                      </tr>
                    );
                  })
                ) : (
                  <tr>
                    <td colSpan={7} className="esq">
                      Sem colaboradores com leitura.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
          <small className="db-nota">
            Clique no colaborador para ver o histórico dia a dia. Ranking pelo índice acumulado (
            {D.parameters?.memoryDays ?? 30} dias).
          </small>
        </Card>
        <Card
          title={h24 ? "Leituras mais baixas das últimas 24 h" : "Leituras mais baixas do período"}
        >
          {highlights.length ? (
            <div className="db-tab">
              <table>
                <thead>
                  <tr>
                    <th className="esq">Colaborador</th>
                    <th>Dia</th>
                    <th>Hora</th>
                    <th>Índice</th>
                    <th>Origem</th>
                  </tr>
                </thead>
                <tbody>
                  {highlights.map((d, k) => (
                    <tr key={k} className="clic" onClick={() => onPerson(d.personId)}>
                      <td className="esq">{d.name}</td>
                      <td>{br(d.day)}</td>
                      <td>{hhmm(d.takenAt)}</td>
                      <td>
                        <b style={{ color: color(d.serenity) }}>{n1(d.serenity)}%</b>
                      </td>
                      <td>
                        <small>{d.source}</small>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="db-vazio">Sem leituras.</div>
          )}
        </Card>
        <Card wide title="Dias do período">
          <div className="db-tab">
            <table>
              <thead>
                <tr>
                  <th className="esq">Dia</th>
                  <th>Índice médio</th>
                  <th>Mediana</th>
                  <th>Pior</th>
                  <th>Melhor</th>
                  <th>Estabilidade</th>
                  <th>Colaboradores</th>
                  <th>Observação</th>
                  <th>Leituras</th>
                </tr>
              </thead>
              <tbody>
                {S.length ? (
                  [...S].reverse().map((d, k) => (
                    <tr key={k}>
                      <td className="esq">
                        {br(d.day)} <small>{h24 ? "" : weekday(d.day)}</small>
                      </td>
                      <td>
                        <b style={{ color: color(d.average) }}>{n1(d.average)}%</b>
                      </td>
                      <td>{n1(d.median)}%</td>
                      <td>{n1(d.worst)}%</td>
                      <td>{n1(d.best)}%</td>
                      <td>{n1(d.stability)}%</td>
                      <td>{d.people}</td>
                      <td>
                        {d.alert ? (
                          <span style={{ color: "#f97316" }}>{d.alert} em observação</span>
                        ) : (
                          <span style={{ color: "#6af2c5" }}>todos favoráveis/atenção</span>
                        )}
                      </td>
                      <td>{d.readings}</td>
                    </tr>
                  ))
                ) : (
                  <tr>
                    <td colSpan={9} className="esq">
                      Sem dados.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </Card>
        {worstDay ? (
          <Card title="Dia de atenção">
            <div className="db-kpi" style={{ ["--c" as string]: color(worstDay.average) }}>
              <div className="t">
                {br(worstDay.day)} · {weekday(worstDay.day)}
              </div>
              <div className="v" style={{ color: color(worstDay.average) }}>
                {n1(worstDay.average)}%
              </div>
              <div className="s">
                {worstDay.people} colaborador(es) · {worstDay.alert} em observação · estabilidade{" "}
                {n1(worstDay.stability)}%
              </div>
            </div>
            <small className="db-nota">
              Pior média da janela. Vale cruzar com a agenda do setor (fechamento, pico de produção,
              plantão, falta de gente, mudança de escala).
            </small>
          </Card>
        ) : null}
      </div>
    </>
  );
}
