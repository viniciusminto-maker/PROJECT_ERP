/* Peças comuns das rotinas: empresas, opções do tratamento, acompanhar um processamento e escolher colaboradores */
import { useEffect, useRef, useState } from "react";
import { routinesService } from "../../service/routines";
import { Notice } from "../common/Notice";
import { Modal } from "../common/Modal";
import { errorText } from "../../utils/format";
import { progress } from "../../utils/closure/rules";
import "../../assets/styles/closure.css";
import "../../assets/styles/report.css";
import "../../assets/styles/person.css";
import "../../assets/styles/registrations.css";
import "../../assets/styles/routines.css";

/** empresa de GET /api/closure/companies (o que as rotinas usam) */
export interface RoutineCompany {
  id: number;
  code?: number | string | null;
  name: string;
  /** período aberto (aaaa-mm-dd) */
  start: string;
  end: string;
}
/** colaborador de GET /api/routines/persons e das programações de abono */
export interface RoutinePerson {
  id: number;
  name: string;
  badge: string | number;
  companyId?: number | null;
  openPeriodStart?: string | null;
}
/* ---------- processamento em segundo plano (/api/routines/job/{id}) ---------- */
interface Job {
  id: string | number;
  type?: string;
  /** running | ok | error */
  status: string;
  done?: number;
  total?: number;
  message?: string;
  errors?: Array<{ name?: string; employeeId?: number; error: string }>;
}
export function Process({ job, onFinish }: { job: Job; onFinish?: (j: Job) => void }) {
  const [j, setJ] = useState<Job>(job);
  const [error, setError] = useState("");
  const end = useRef(onFinish);
  useEffect(() => {
    end.current = onFinish;
  }, [onFinish]);
  useEffect(() => {
    let alive = true;
    const t = setInterval(async () => {
      try {
        const r = await routinesService.job<Job>(job.id);
        if (!alive) return;
        setJ(r);
        if (r.status !== "running") {
          clearInterval(t);
          end.current?.(r);
        }
      } catch (e) {
        clearInterval(t);
        if (alive) setError(errorText(e));
      }
    }, 1500);
    return () => {
      alive = false;
      clearInterval(t);
    };
  }, [job.id]);
  if (error) return <Notice text={error} />;
  if (j.status === "running")
    return (
      <div className="fp-prog">
        <div className="barra">
          <i style={{ width: progress(j.done, j.total) + "%" }} />
        </div>
        <small>
          {j.total ? `${Math.round(j.done ?? 0)}/${j.total} · ` : ""}
          {j.message}
        </small>
      </div>
    );
  return (
    <>
      <Notice type={j.status === "ok" ? "info" : "warn"} text={j.message} />
      {j.errors?.length ? (
        <details className="fp-erros">
          <summary>{j.errors.length} com erro</summary>
          {j.errors.slice(0, 200).map((x, i) => (
            <div key={i}>
              {x.name || x.employeeId}: {x.error}
            </div>
          ))}
        </details>
      ) : null}
    </>
  );
}

/* ---------- escolher colaboradores (todos marcados) ---------- */
export function ChoosePersons({
  title,
  list,
  text,
  ok = "Recalcular selecionados",
  onChoose,
  onCancel,
}: {
  title: string;
  list: RoutinePerson[];
  text?: string;
  ok?: string;
  onChoose: (pks: number[]) => void;
  onCancel: () => void;
}) {
  const [sel, setSel] = useState<Set<number>>(() => new Set(list.map((p) => p.id)));
  const [f, setF] = useState("");
  const t = f.trim().toLowerCase();
  const vis = list.filter((p) => !t || `${p.name} ${p.badge}`.toLowerCase().includes(t));
  return (
    <Modal
      title={title}
      isOpen
      onClose={onCancel}
      width={640}
      footer={
        <>
          <span style={{ marginRight: "auto", color: "var(--text-muted-fg)", fontSize: 13 }}>
            {sel.size} marcado(s)
          </span>
          <button className="btn ghost" onClick={onCancel}>
            Cancelar
          </button>
          <button className="btn primary" disabled={!sel.size} onClick={() => onChoose([...sel])}>
            {ok}
          </button>
        </>
      }
    >
      <div style={{ fontSize: 13.5, color: "var(--text-fg)", lineHeight: 1.5 }}>
        {text ? <>{text}</> : null}
        <div className="f" style={{ margin: "8px 0" }}>
          <input
            value={f}
            onChange={(e) => setF(e.target.value)}
            placeholder="Filtrar por nome ou crachá…"
          />
        </div>
        <label className="ck">
          <input
            type="checkbox"
            checked={vis.length > 0 && vis.every((p) => sel.has(p.id))}
            onChange={(e) =>
              setSel((s) => {
                const n = new Set(s);
                for (const p of vis) {
                  if (e.target.checked) n.add(p.id);
                  else n.delete(p.id);
                }
                return n;
              })
            }
          />{" "}
          Marcar / desmarcar todos
        </label>
        <div
          style={{
            maxHeight: 300,
            overflow: "auto",
            border: "1px solid var(--border-bd)",
            borderRadius: 8,
            marginTop: 6,
          }}
        >
          <table style={{ width: "100%", borderCollapse: "collapse", fontSize: 13 }}>
            <tbody>
              {vis.map((p) => (
                <tr key={p.id} style={{ borderBottom: "1px solid var(--border-bd)" }}>
                  <td style={{ padding: "5px 8px", width: 28 }}>
                    <input
                      type="checkbox"
                      checked={sel.has(p.id)}
                      onChange={(e) =>
                        setSel((s) => {
                          const n = new Set(s);
                          if (e.target.checked) n.add(p.id);
                          else n.delete(p.id);
                          return n;
                        })
                      }
                    />
                  </td>
                  <td>{p.name}</td>
                  <td style={{ color: "var(--text-muted-fg)" }}>{p.badge}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </Modal>
  );
}
