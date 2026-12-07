import { useEffect, useState } from "react";
import { nr1Service } from "../../service/nr1";
import { Modal } from "../common/Modal";
import { errorText } from "../../utils/format";
import { br } from "../../utils/reports/formats";
import { Card, Kpi } from "./Charts";
import { Nr1Series, PercentBar } from "./Nr1Series";
import type { Nr1State, Nr1History } from "../../model/nr1";
import { isFiniteNumber, n1, hhmm, color, trend } from "../../utils/dashboards/nr1";

export function History({
  pk,
  state,
  onClose,
}: {
  pk: number;
  state: Nr1State;
  onClose: () => void;
}) {
  const [H, setH] = useState<Nr1History | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    nr1Service
      .person(pk, state.from, state.to, state.window)
      .then((h) =>
        setH({ ...h, days: (h.days ?? []).map((d) => ({ ...d, readings: d.readings ?? [] })) }),
      )
      .catch((e: unknown) => setError(errorText(e)));
  }, [pk, state.from, state.to, state.window]);
  const title = H
    ? `NR-1 · ${H.person.name}${H.person.badge ? ` (crachá ${H.person.badge})` : ""}`
    : "NR-1 · histórico";
  if (!H)
    return (
      <Modal width={960} title={title} isOpen onClose={onClose}>
        {error ? (
          <div className="aviso">
            <i className="ti ti-alert-circle" />
            <span>{error}</span>
          </div>
        ) : (
          <div className="rel-saida">
            <div className="vazio">
              <i className="ti ti-loader-2" /> Carregando…
            </div>
          </div>
        )}
      </Modal>
    );
  const c = H.color || color(H.index);
  const t = trend(H.trend);
  const readings = H.days.reduce((s, d) => s + d.readings.length, 0);
  const worst = [...H.days].sort((a, b) => (a.index ?? 0) - (b.index ?? 0))[0];
  const h24 = state.window === "24h";
  return (
    <Modal
      width={960}
      title={title}
      isOpen
      onClose={onClose}
      footer={
        <button className="btn primary" onClick={onClose}>
          Fechar
        </button>
      }
    >
      <div className="db-kpis" style={{ marginTop: 8 }}>
        <Kpi
          valueColor
          t="Índice acumulado"
          v={n1(H.index) + "%"}
          s={<b style={{ color: c }}>{H.band || "—"}</b>}
          color={c}
          hint={H.advice ?? undefined}
        />
        <Kpi
          valueColor
          t="Tendência"
          v={`${t.ico} ${t.txt}`}
          s={
            isFiniteNumber(H.trend?.change)
              ? `${H.trend.change > 0 ? "+" : ""}${n1(H.trend.change)} pontos · janela de ${H.trend.window ?? ""} dia(s)`
              : "precisa de 3+ dias de leitura"
          }
          color={t.cor}
        />
        <Kpi
          valueColor
          t="Leituras"
          v={String(readings)}
          s={`${H.days.length} dia(s) com leitura`}
          color="#7deee6"
        />
        {worst ? (
          <Kpi
            valueColor
            t="Pior dia"
            v={br(worst.day)}
            s={`índice ${n1(worst.index)}% · ${worst.readings.length} leitura(s)`}
            color={color(worst.index)}
          />
        ) : null}
      </div>
      {H.advice ? (
        <div className="aviso info" style={{ marginTop: 10 }}>
          <i className="ti ti-bulb" />
          <span>
            <b>O que fazer:</b> {H.advice}
          </span>
        </div>
      ) : null}
      <Card wide title={h24 ? "Índice do dia (janela de 24 h)" : "Índice por dia"}>
        <Nr1Series
          time={h24}
          series={H.days.map((d) => ({
            day: d.day,
            average: d.index,
            worst: d.worst,
            best: d.index,
            people: 1,
            readings: d.readings.length,
            alert: (d.level ?? 0) >= 3 ? 1 : 0,
            favorable: d.level === 0 ? 1 : 0,
            stability: d.stability,
          }))}
        />
      </Card>
      <Card wide title="Cada leitura do período">
        <div className="db-tab">
          <table>
            <thead>
              <tr>
                <th className="esq">Dia</th>
                <th>Hora</th>
                <th>Índice</th>
                <th>Tristeza</th>
                <th>Tensão</th>
                <th>Fadiga</th>
                <th>Estresse</th>
                <th>Origem</th>
              </tr>
            </thead>
            <tbody>
              {readings ? (
                [...H.days].reverse().flatMap((d) =>
                  d.readings.map((l, k) => (
                    <tr key={d.day + k}>
                      <td className="esq">{br(d.day)}</td>
                      <td>{hhmm(l.takenAt)}</td>
                      <td>
                        <b style={{ color: color(l.serenity) }}>{n1(l.serenity)}%</b>
                      </td>
                      <td>
                        <PercentBar v={l.sadness} />
                      </td>
                      <td>
                        <PercentBar v={l.tension} />
                      </td>
                      <td>
                        <PercentBar v={l.fatigue} />
                      </td>
                      <td>
                        <PercentBar v={l.stress} />
                      </td>
                      <td>
                        <small>{l.source}</small>
                      </td>
                    </tr>
                  )),
                )
              ) : (
                <tr>
                  <td colSpan={8} className="esq">
                    Sem leituras.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
        <small className="db-nota">
          Cada linha é uma batida de ponto. Tristeza/tensão derrubam o índice; leituras neutras e
          parecidas entre si elevam.
        </small>
      </Card>
      {H.warning ? (
        <div className="aviso warn" style={{ marginTop: 12 }}>
          <i className="ti ti-alert-triangle" />
          <span>{H.warning}</span>
        </div>
      ) : null}
    </Modal>
  );
}
