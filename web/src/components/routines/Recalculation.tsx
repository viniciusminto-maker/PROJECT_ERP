/* Rotinas › Recálculo (mesmas rotas do painel atual) */
import { useState } from "react";
import { routinesService } from "../../service/routines";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr, errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { todayIso, companyName } from "../../utils/routines/format";
import type { JobRef } from "../../model/routines";
import { ChoosePersons, Process, type RoutinePerson } from "./shared";
import { useCompanies } from "./data";

/* ================= RECÁLCULO ================= */
export function Recalculation() {
  const toast = useToast();
  const { companies, error } = useCompanies();
  const [company, setCompany] = useState("");
  const [start, setStart] = useState<string | null>(null);
  const [end, setEnd] = useState(todayIso);
  const [who, setWho] = useState<"todos" | "escolher">("todos");
  const [choosing, setChoosing] = useState<RoutinePerson[] | null>(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [job, setJob] = useState<JobRef | null>(null);
  const [today] = useState(todayIso);
  const effectiveStart = start ?? companies?.[0]?.start ?? today;
  const allOption = (companies?.length ?? 0) > 1;
  const effectiveCompany = company || (allOption ? "" : String(companies?.[0]?.id ?? ""));
  async function go(persons: number[] | null) {
    try {
      const j = await routinesService.recalculate({
        companyId: Number(effectiveCompany) || null,
        start: effectiveStart,
        end,
        employeeIds: persons,
      });
      setJob(j.job);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  async function ask() {
    if (!effectiveStart || !end || effectiveStart > end)
      return toast("Confira as datas (a inicial não pode ser maior que a final).", "erro");
    if (who === "escolher") {
      try {
        setChoosing((await routinesService.persons<RoutinePerson[]>(effectiveCompany)) ?? []);
      } catch (e) {
        toast(errorText(e), "erro");
      }
    } else setConfirmOpen(true);
  }
  return (
    <>
      <PageHeader
        title="Recálculo"
        text="Recalcula marcações e eventos de qualquer período, inclusive datas antigas (dia futuro nunca é calculado)"
      />
      <Notice text={error} />
      <div className="panel-card">
        <div className="fgrid">
          <Field label="Empresa">
            <select value={effectiveCompany} onChange={(e) => setCompany(e.target.value)}>
              {allOption ? <option value="">Todas as empresas</option> : null}
              {(companies ?? []).map((x) => (
                <option key={x.id} value={String(x.id)}>
                  {companyName(x)}
                </option>
              ))}
            </select>
          </Field>
          <Field label="De">
            <input type="date" value={effectiveStart} onChange={(e) => setStart(e.target.value)} />
          </Field>
          <Field label="Até">
            <input type="date" value={end} max={today} onChange={(e) => setEnd(e.target.value)} />
          </Field>
          <Field label="Quem">
            <select value={who} onChange={(e) => setWho(e.target.value as "todos" | "escolher")}>
              <option value="todos">Todos os colaboradores ativos</option>
              <option value="escolher">Escolher colaboradores…</option>
            </select>
          </Field>
        </div>
        <div className="aviso info" style={{ marginTop: 10 }}>
          <i className="ti ti-info-circle" />
          <span>
            O recálculo refaz as marcações importadas e os eventos dos dias. Se o período já estiver{" "}
            <b>fechado</b>, reabra no Fechamento e feche de novo para o resumo e o banco de horas
            refletirem.
          </span>
        </div>
        <div style={{ marginTop: 12 }}>
          <button className="btn primary" disabled={job?.status === "running"} onClick={ask}>
            <i className="ti ti-refresh" /> Recalcular
          </button>
        </div>
        {job ? (
          <div style={{ marginTop: 12 }}>
            <Process key={String(job.id)} job={job} onFinish={(j) => setJob(j)} />
          </div>
        ) : null}
      </div>
      {choosing ? (
        <ChoosePersons
          title="Escolher colaboradores"
          list={choosing}
          onCancel={() => setChoosing(null)}
          onChoose={(pks) => {
            setChoosing(null);
            void go(pks);
          }}
        />
      ) : null}
      <Modal
        title="Recalcular"
        isOpen={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        width={640}
        footer={
          <>
            <button className="btn ghost" onClick={() => setConfirmOpen(false)}>
              Cancelar
            </button>
            <button
              className="btn primary"
              onClick={() => {
                setConfirmOpen(false);
                void go(null);
              }}
            >
              Recalcular
            </button>
          </>
        }
      >
        <p style={{ margin: 0, fontSize: 13.5, lineHeight: 1.5 }}>
          Recalcular <b>todos os colaboradores ativos</b>
          {effectiveCompany ? " da empresa escolhida" : " de todas as empresas"} de{" "}
          <b>{formatDateBr(effectiveStart)}</b> a <b>{formatDateBr(end > today ? today : end)}</b>?
        </p>
      </Modal>
    </>
  );
}
