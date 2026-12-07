/* ---------- gráfico do índice (0..100) ---------- */
import { br } from "../../utils/reports/formats";
import type { SeriesDay } from "../../model/nr1";
import { isFiniteNumber, n1, color, bandName, weekday } from "../../utils/dashboards/nr1";

export function Nr1Series({ series, time }: { series: SeriesDay[]; time: boolean }) {
  if (!series.length) return <div className="db-vazio">Nenhuma leitura na janela.</div>;
  const W = 760,
    H = 210,
    pl = 46,
    pb = 26,
    pt = 12;
  const x = (i: number) =>
    pl + (series.length === 1 ? (W - pl - 10) / 2 : (i * (W - pl - 10)) / (series.length - 1));
  const y = (v: number) => pt + (H - pt - pb) * (1 - v / 100);
  const wd = series.length === 1 ? W - pl - 10 : (W - pl) / series.length;
  const step = Math.max(1, Math.ceil(series.length / 12));
  const path = (k: "average" | "worst" | "best") =>
    series.map((d, i) => `${i ? "L" : "M"}${x(i).toFixed(1)},${y(d[k] ?? 0).toFixed(1)}`).join("");
  return (
    <>
      <svg viewBox={`0 0 ${W} ${H}`} className="db-linhas" role="img" aria-label="Índice NR-1">
        {[0, 25, 50, 75, 100].map((v) => (
          <g key={v}>
            <line x1={pl} x2={W - 10} y1={y(v)} y2={y(v)} className="g" />
            <text x={pl - 6} y={y(v) + 4} textAnchor="end">
              {v}%
            </text>
          </g>
        ))}
        {series.map((d, i) =>
          i % step ? null : (
            <text key={i} x={x(i)} y={H - 6} textAnchor="middle">
              {br(d.day).slice(0, 5)}
            </text>
          ),
        )}
        <path d={path("average")} stroke="#7deee6" />
        <path d={path("worst")} stroke="#f97316" strokeDasharray="5 4" />
        <path d={path("best")} stroke="#84cc16" strokeDasharray="3 3" />
        {series.map((d, i) => (
          <circle
            key={i}
            cx={x(i).toFixed(1)}
            cy={y(d.average ?? 0).toFixed(1)}
            r="3.2"
            fill={color(d.average)}
          />
        ))}
        {series.map((d, i) => (
          <rect
            key={i}
            x={(x(i) - wd / 2).toFixed(1)}
            y={pt}
            width={wd.toFixed(1)}
            height={H - pt - pb}
            className="hov"
          >
            <title>{`${br(d.day)}${time ? "" : ` (${weekday(d.day)})`}\nÍndice médio: ${n1(d.average)}% (${bandName(d.average)})\nMediana: ${n1(d.median)}% · pior: ${n1(d.worst)}%\nColaboradores: ${d.people ?? ""} · leituras: ${d.readings ?? ""}\nEm observação: ${d.alert ?? ""} · favoráveis: ${d.favorable ?? ""}\nEstabilidade média: ${n1(d.stability)}%`}</title>
          </rect>
        ))}
      </svg>
      <div className="db-leg">
        <span>
          <i style={{ background: "#0f766e" }} />
          Índice médio do dia
        </span>
        <span>
          <i style={{ background: "#f97316" }} />
          Pior do dia
        </span>
        <span>
          <i style={{ background: "#84cc16" }} />
          Melhor do dia
        </span>
      </div>
    </>
  );
}
export function PercentBar({ v }: { v?: number | null }) {
  if (!isFiniteNumber(v)) return <small>—</small>;
  const p = Math.round(v * 100);
  const c = p >= 60 ? "#ef4444" : p >= 30 ? "#f59e0b" : "#10b981";
  return (
    <span title={`${p}%`}>
      <span className="nr1-barra">
        <span style={{ width: p + "%", background: c }} />
      </span>{" "}
      <small>{p}%</small>
    </span>
  );
}
