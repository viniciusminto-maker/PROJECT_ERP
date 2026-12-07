/* Rotinas › Programação de abonos: lista, edição e oferta de recálculo das datas que já passaram */
import { useEffect, useState } from "react";
import { routinesService } from "../../service/routines";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { formatDateBr, errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { todayIso } from "../../utils/routines/format";
import { pastRecalculation, toHm } from "../../utils/routines/daily";
import type { AllowanceScheduleList, ScheduleScope } from "../../model/routines";
import { ChoosePersons, type RoutinePerson } from "./shared";
import { EditAllowanceSchedule } from "./EditAllowanceSchedule";

/* ================= PROGRAMAÇÃO DE ABONOS ================= */
export function AllowanceSchedule() {
  const [data, setData] = useState<{
    items: AllowanceScheduleList[];
    nextCode?: number;
  } | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<number | "novo" | null>(null);
  const [recalc, setRecalc] = useState<{ dates: string[]; employeeIds: number[] } | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    routinesService
      .allowanceSchedules()
      .then((r) => setData({ items: r.items ?? [], nextCode: r.nextCode }))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  const after = (
    before: ScheduleScope | undefined,
    now: { employeeIds: number[]; dates: string[] },
  ) => {
    setEdit(null);
    setN((x) => x + 1);
    const { dates, employeeIds } = pastRecalculation(before, now, todayIso());
    if (dates.length && employeeIds.length) setRecalc({ dates, employeeIds });
  };
  if (edit !== null)
    return (
      <EditAllowanceSchedule
        id={edit === "novo" ? null : edit}
        nextCodeValue={data?.nextCode ?? 1}
        onClose={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
        onSaved={after}
      />
    );
  return (
    <>
      <PageHeader
        title="Programação de abonos"
        text="Abonos programados por data e colaborador: o cálculo aplica sozinho quando calcula o dia (igual ao legado)"
      >
        <button className="btn primary" onClick={() => setEdit("novo")}>
          <i className="ti ti-plus" /> Nova programação
        </button>
      </PageHeader>
      <Notice text={error} />
      <div className="panel-card">
        <table className="data-table">
          <thead>
            <tr>
              <th>Código</th>
              <th>Descrição</th>
              <th>Abona → para</th>
              <th>Quanto</th>
              <th>Datas</th>
              <th>Colaboradores</th>
            </tr>
          </thead>
          <tbody>
            {(data?.items ?? []).map((x) => (
              <tr key={x.id} style={{ cursor: "pointer" }} onClick={() => setEdit(x.id)}>
                <td className="cod">{x.code}</td>
                <td>
                  <b>{x.description}</b>
                  {x.justification ? (
                    <>
                      <br />
                      <small>{x.justification}</small>
                    </>
                  ) : null}
                </td>
                <td>
                  {x.origin ?? ""} → {x.destination ?? ""}
                </td>
                <td>{x.type === "P" ? "até " + toHm(x.value) : "todo o evento"}</td>
                <td>
                  {x.dateCount}
                  {x.firstDate ? (
                    <>
                      <br />
                      <small>
                        {formatDateBr(x.firstDate)}
                        {x.lastDate !== x.firstDate ? " a " + formatDateBr(x.lastDate) : ""}
                      </small>
                    </>
                  ) : null}
                </td>
                <td>
                  <span className={"tag" + (x.employeeCount ? " azul" : "")}>
                    {x.employeeCount}
                  </span>
                </td>
              </tr>
            ))}
            {data && !data.items.length ? (
              <tr>
                <td colSpan={6}>Nenhuma programação.</td>
              </tr>
            ) : null}
          </tbody>
        </table>
        {!data && !error ? <div className="empty-state">Carregando…</div> : null}
      </div>
      {recalc ? (
        <OfferRecalculation
          dates={recalc.dates}
          persons={recalc.employeeIds}
          onEnd={() => setRecalc(null)}
        />
      ) : null}
    </>
  );
}

/** a programação tem datas que já passaram: oferece recalcular (todos ou escolhidos) */
function OfferRecalculation({
  dates,
  persons,
  onEnd,
}: {
  dates: string[];
  persons: number[];
  onEnd: () => void;
}) {
  const toast = useToast();
  const [list, setList] = useState<RoutinePerson[] | null>(null);
  const [choosing, setChoosing] = useState(false);
  useEffect(() => {
    routinesService
      .persons<RoutinePerson[]>()
      .then((r) => setList((r ?? []).filter((x) => persons.includes(x.id))))
      .catch(() => setList([]));
  }, [persons]);
  async function go(pks: number[]) {
    onEnd();
    try {
      await routinesService.recalculate({ dates, employeeIds: pks });
      toast(`Recalculando ${pks.length} colaborador(es)…`);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  useEffect(() => {
    if (list && !list.length) onEnd();
  }, [list, onEnd]);
  if (!list || !list.length) return null;
  if (choosing)
    return (
      <ChoosePersons
        title="Quem recalcular"
        list={list}
        onCancel={onEnd}
        onChoose={(pks) => void go(pks)}
      />
    );
  return (
    <Modal
      title="Programação de abono"
      isOpen
      onClose={() => {
        onEnd();
        toast("Sem recálculo: os dias que já passaram continuam com o cálculo de antes.", "erro");
      }}
      width={640}
      footer={
        <>
          <button
            className="btn ghost"
            onClick={() => {
              onEnd();
              toast(
                "Sem recálculo: os dias que já passaram continuam com o cálculo de antes.",
                "erro",
              );
            }}
          >
            Não recalcular
          </button>
          <button className="btn ghost" onClick={() => setChoosing(true)}>
            Selecionar quem recalcular
          </button>
          <button className="btn primary" onClick={() => void go(list.map((x) => x.id))}>
            Recalcular para todos ({list.length})
          </button>
        </>
      }
    >
      <p style={{ margin: 0, fontSize: 13.5, lineHeight: 1.5 }}>
        A programação tem data(s) que já passaram: o cálculo aplica (ou tira) o abono ao recalcular.
        Dia(s):{" "}
        <b>
          {dates.length > 12
            ? dates.slice(0, 12).map(formatDateBr).join(", ") + "…"
            : dates.map(formatDateBr).join(", ")}
        </b>
        . <b>{list.length}</b> colaborador(es).
      </p>
    </Modal>
  );
}
