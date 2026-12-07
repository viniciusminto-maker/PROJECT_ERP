/* Gráficos SVG e cartões dos painéis (gerencial, absenteísmo e NR-1) — sem dependência */
import type { CSSProperties, ReactNode } from "react";
import { csvText, type Row } from "../../utils/reports/formats";
import { pct, pctS, type Sums } from "../../utils/dashboards/data";
import "../../assets/styles/dashboards.css";

const NONE = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];

export interface Series {
  k: string;
  nome: string;
  cor: string;
}
export interface BarItem {
  chave: number;
  rot: string;
  v: Sums;
}
export function HorizontalBars({
  items,
  series,
  fmt,
  stacked,
  total,
  onItemClick,
}: {
  items: BarItem[];
  series: Series[];
  fmt: (n: number) => string;
  stacked?: boolean;
  total?: (i: BarItem) => ReactNode;
  onItemClick?: (key: number) => void;
}) {
  if (!items.length) return <div className="db-vazio">Sem dados.</div>;
  const max = Math.max(
    1,
    ...items.map((i) =>
      stacked
        ? series.reduce((s, x) => s + (i.v[x.k] ?? 0), 0)
        : Math.max(...series.map((x) => i.v[x.k] ?? 0)),
    ),
  );
  return (
    <div className="db-barras">
      {items.map((i) => (
        <div
          key={i.chave}
          className={"lin" + (onItemClick ? " clic" : "")}
          onClick={onItemClick ? () => onItemClick(i.chave) : undefined}
        >
          <div className="rot" title={i.rot}>
            {i.rot}
          </div>
          <div className="bar">
            {stacked ? (
              <div className="trilho">
                {series
                  .filter((x) => (i.v[x.k] ?? 0) > 0)
                  .map((x) => (
                    <span
                      key={x.k}
                      style={{ width: ((i.v[x.k] ?? 0) / max) * 100 + "%", background: x.cor }}
                      title={`${x.nome}: ${fmt(i.v[x.k] ?? 0)}`}
                    />
                  ))}
              </div>
            ) : (
              series.map((x) => (
                <div key={x.k} className="trilho fino">
                  <span
                    style={{ width: ((i.v[x.k] ?? 0) / max) * 100 + "%", background: x.cor }}
                    title={`${x.nome}: ${fmt(i.v[x.k] ?? 0)}`}
                  />
                </div>
              ))
            )}
          </div>
          <div className="val">{total?.(i)}</div>
        </div>
      ))}
    </div>
  );
}
export function LineChart({
  days,
  series,
  fmt,
}: {
  days: Array<{ dia: string; v: Sums }>;
  series: Series[];
  fmt: (n: number) => string;
}) {
  if (days.length < 2)
    return <div className="db-vazio">Período curto demais para a série diária.</div>;
  const W = 720,
    H = 200,
    pl = 44,
    pb = 22,
    pt = 10;
  const max = Math.max(1e-9, ...days.flatMap((d) => series.map((s) => d.v[s.k] ?? 0)));
  const x = (i: number) => pl + (i * (W - pl - 8)) / (days.length - 1);
  const y = (v: number) => pt + (H - pt - pb) * (1 - v / max);
  const step = Math.ceil(days.length / 10);
  const wd = (W - pl) / days.length;
  return (
    <>
      <svg
        viewBox={`0 0 ${W} ${H}`}
        className="db-linhas"
        role="img"
        aria-label={series.map((s) => s.nome).join(", ") + " por dia"}
      >
        {[0, 0.25, 0.5, 0.75, 1].map((f) => (
          <g key={f}>
            <line x1={pl} x2={W - 8} y1={y(max * f)} y2={y(max * f)} className="g" />
            <text x={pl - 6} y={y(max * f) + 4} textAnchor="end">
              {fmt(max * f)}
            </text>
          </g>
        ))}
        {days.map((d, i) =>
          i % step ? null : (
            <text key={d.dia} x={x(i)} y={H - 6} textAnchor="middle">
              {d.dia.slice(8, 10)}/{d.dia.slice(5, 7)}
            </text>
          ),
        )}
        {series.map((s) => (
          <path
            key={s.k}
            d={days
              .map((d, i) => `${i ? "L" : "M"}${x(i).toFixed(1)},${y(d.v[s.k] ?? 0).toFixed(1)}`)
              .join("")}
            stroke={s.cor}
          />
        ))}
        {days.map((d, i) => (
          <rect
            key={d.dia}
            x={x(i) - wd / 2}
            y={pt}
            width={wd}
            height={H - pt - pb}
            className="hov"
          >
            <title>{`${d.dia.split("-").reverse().join("/")} (${NONE[new Date(d.dia + "T12:00").getDay()]})\n${series.map((s) => `${s.nome}: ${fmt(d.v[s.k] ?? 0)}`).join("\n")}`}</title>
          </rect>
        ))}
      </svg>
      <div className="db-leg">
        {series.map((s) => (
          <span key={s.k}>
            <i style={{ background: s.cor }} />
            {s.nome}
          </span>
        ))}
      </div>
    </>
  );
}
export function Donut({
  items,
  fmt,
}: {
  items: Array<{ rot: string; v: number; cor: string }>;
  fmt: (n: number) => string;
}) {
  const vis = items.filter((i) => i.v > 0);
  const tot = vis.reduce((s, i) => s + i.v, 0);
  if (!tot) return <div className="db-vazio">Sem dados.</div>;
  const R = 70,
    r = 44,
    c = 80;
  const p = (ang: number, rr: number) =>
    `${(c + rr * Math.cos(ang)).toFixed(2)},${(c + rr * Math.sin(ang)).toFixed(2)}`;
  const arcs = vis.reduce<{ a: number; l: Array<{ d: string; i: (typeof vis)[number] }> }>(
    (acc, i) => {
      const a = acc.a;
      const a2 = a + (i.v / tot) * Math.PI * 2 - 1e-6;
      const g = a2 - a > Math.PI ? 1 : 0;
      return {
        a: a2,
        l: [
          ...acc.l,
          {
            d: `M${p(a, R)}A${R},${R} 0 ${g} 1 ${p(a2, R)}L${p(a2, r)}A${r},${r} 0 ${g} 0 ${p(a, r)}Z`,
            i,
          },
        ],
      };
    },
    { a: -Math.PI / 2, l: [] },
  ).l;
  return (
    <div className="db-rosca">
      <svg viewBox="0 0 160 160" role="img" aria-label="Composição">
        {arcs.map(({ d, i }) => (
          <path key={i.rot} d={d} fill={i.cor}>
            <title>{`${i.rot}: ${fmt(i.v)} (${pctS(pct(i.v, tot))})`}</title>
          </path>
        ))}
        <text x="80" y="78" textAnchor="middle" className="t1">
          {fmt(tot)}
        </text>
        <text x="80" y="96" textAnchor="middle" className="t2">
          total
        </text>
      </svg>
      <div className="db-leg col">
        {vis.map((i) => (
          <span key={i.rot}>
            <i style={{ background: i.cor }} />
            {i.rot} <b>{fmt(i.v)}</b> <small>{pctS(pct(i.v, tot))}</small>
          </span>
        ))}
      </div>
    </div>
  );
}
export const Kpi = ({
  t,
  v,
  s,
  color,
  hint,
  valueColor,
}: {
  t: string;
  v: string;
  s?: ReactNode;
  color: string;
  hint?: string;
  valueColor?: boolean;
}) => (
  <div className="db-kpi" style={{ "--c": color } as CSSProperties} title={hint}>
    <div className="t">{t}</div>
    <div className="v" style={valueColor ? { color: color } : undefined}>
      {v}
    </div>
    <div className="s">{s}</div>
  </div>
);
export const Card = ({
  title,
  wide,
  children,
}: {
  title: ReactNode;
  wide?: boolean;
  children: ReactNode;
}) => (
  <div className={"db-card" + (wide ? " larga" : "")}>
    <h3>{title}</h3>
    {children}
  </div>
);
function downloadCsv(rows: Row[], name: string) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([csvText(rows)], { type: "text/csv;charset=utf-8" }));
  a.download = name + ".csv";
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 2000);
}
export const CsvButton = ({ rows, name }: { rows: () => Row[]; name: string }) => (
  <button className="btn ghost mini" onClick={() => downloadCsv(rows(), name)}>
    <i className="ti ti-file-spreadsheet" /> CSV
  </button>
);
