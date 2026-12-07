/* ---------- cartões com os totais do período ---------- */
import type { ReactNode } from "react";
import { isExcused } from "../../utils/timesheet/marks";
import type { Day, Grid } from "../../model/timesheet";

export function Dashboard({ grid: G }: { grid: Grid }) {
  const qty = (s: Day["status"]) =>
    G.days.filter((d) => d.status === s && !(s === "absence" && isExcused(d))).length;
  const allowanceCount = G.days.filter(isExcused).length;
  const cards: ReactNode[] = [];
  if (qty("absence"))
    cards.push(<Card key="f" cssClass="vermelho" title="Faltas (dias)" value={qty("absence")} />);
  if (allowanceCount)
    cards.push(<Card key="a" title="Dias abonados" value={allowanceCount} color="#73f3e7" />);
  if (qty("alert"))
    cards.push(<Card key="l" cssClass="alerta" title="Dias com alerta" value={qty("alert")} />);
  G.columns.forEach((col, i) => {
    const t = G.totals[i];
    if (t) cards.push(<Card key={"c" + i} title={col} value={t} />);
  });
  G.otherTotals.forEach((o, i) =>
    cards.push(<Card key={"o" + i} cssClass="azul" title={o.description} value={o.total} />),
  );
  return (
    <div className="tr-dash">
      {cards.length ? cards : <Card title="Sem eventos no período" value="—" />}
    </div>
  );
}
function Card({
  title,
  value,
  cssClass,
  color,
}: {
  title: string;
  value: ReactNode;
  cssClass?: string;
  color?: string;
}) {
  return (
    <div className={"tr-card" + (cssClass ? " " + cssClass : "")}>
      <span title={title}>{title}</span>
      <b style={color ? { color: color } : undefined}>{value}</b>
    </div>
  );
}
