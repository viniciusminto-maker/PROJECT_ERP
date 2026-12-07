import { useEffect, useState } from "react";
import { errorText } from "../../utils/format";
import { RegistrationList } from "./shared";
import type { Categories, EventListItem } from "./othersTypes";
import { EditEvent } from "./EditEvent";
import { listRegistrations } from "../../service/registrations";

/* ================= EVENTOS ================= */
export function Events() {
  const [data, setData] = useState<{ items: EventListItem[]; categories: Categories } | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<number | "novo" | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    listRegistrations<{ items: EventListItem[]; categories: Categories }>("eventRegistrations")
      .then((r) => setData({ items: r.items ?? [], categories: r.categories ?? [] }))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (edit !== null && data)
    return (
      <EditEvent
        id={edit === "novo" ? null : edit}
        list={data.items}
        categories={data.categories}
        onClose={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
        onSaved={(id) => {
          setEdit(id);
          setN((x) => x + 1);
        }}
      />
    );
  const cat = data?.categories ?? [];
  return (
    <RegistrationList
      title="Eventos"
      sub="Eventos gerados no cálculo: fator, natureza (positivo/negativo), resumo e folha"
      columns={["Código", "Descrição", "Fator", "Natureza", "Resumo / folha"]}
      items={data?.items ?? (error ? [] : null)}
      error={error}
      empty="Nenhum evento."
      onNewItem={() => setEdit("novo")}
      onOpen={(e) => setEdit(e.id)}
      row={(e) => [
        e.code,
        <b key="d">{e.description}</b>,
        e.factor ? Number(e.factor).toFixed(2).replace(".", ",") : "—",
        e.category && cat.some((c) => c.code === e.category) ? (
          <span key="n" className={"tag " + (e.sign === "+" ? "verde" : "laranja")}>
            {e.sign} {cat.find((c) => c.code === e.category)?.name}
          </span>
        ) : (
          <span key="n" className="muted">
            —
          </span>
        ),
        e.summary ? (
          <span key="r">
            {e.summaryCode} – {e.summary}{" "}
            {e.payroll ? <span className="tag azul">folha</span> : null}{" "}
            {e.generatesSummary ? <span className="tag">resumo</span> : null}
          </span>
        ) : (
          <span key="r" className="muted">
            —
          </span>
        ),
      ]}
    />
  );
}
