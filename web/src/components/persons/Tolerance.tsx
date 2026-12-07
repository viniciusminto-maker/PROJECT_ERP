/* Tolerância (atrasos / hora extra): grade completa (entrada, intervalo, saída, diária) */
import { useEffect, useState } from "react";
import { listTolerances, saveTolerance } from "../../service/registrations";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import {
  newTolerance,
  toleranceBody,
  type ToleranceApi,
  type ToleranceForm,
} from "../../utils/persons/sections";

/* ---------- tolerância: grade completa (entrada, intervalo, saída, diária) ---------- */
const MOMENTS: Array<[string, string, string]> = [
  ["entry", "Entrada", "chegada antes/depois do horário"],
  ["break", "Intervalo", "saída e volta da refeição"],
  ["exit", "Saída", "saída antes/depois do horário"],
  ["daily", "Diária", "total do dia (soma de tudo)"],
];
export function Tolerance({
  type,
  id,
  onSaved,
  onClose,
}: {
  type: "late" | "overtime";
  id: number | null;
  onSaved: (code: string) => void;
  onClose: () => void;
}) {
  const [t, setT] = useState<ToleranceForm | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    listTolerances<ToleranceApi[]>(type)
      .then((r) => setT(id ? (r.find((x) => x.id === id) ?? null) : newTolerance(r)))
      .catch((e: unknown) => setError(errorText(e)));
  }, [type, id]);
  const name = type === "overtime" ? "hora extra" : "atrasos";
  async function save() {
    if (!t) return;
    try {
      await saveTolerance(type, toleranceBody(t, id ?? null));
      onSaved(String(t.code));
    } catch (e) {
      setError(errorText(e));
    }
  }
  return (
    <Modal
      title={`${id ? "Editar" : "Nova"} tolerância de ${name}`}
      subtitle={`Minutos tolerados antes de gerar ${type === "overtime" ? "hora extra" : "atraso"}. Deixe em branco o que não se aplica. Vale para todos que usam esta tolerância.`}
      isOpen
      onClose={onClose}
      width={620}
      footer={
        <>
          <button type="button" className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button type="button" className="btn primary" onClick={save} disabled={!t}>
            Salvar
          </button>
        </>
      }
    >
      {t ? (
        <>
          <div className="fgrid">
            <Field label="Código">
              <input
                type="number"
                value={String(t.code)}
                onChange={(e) => setT({ ...t, code: e.target.value })}
              />
            </Field>
            <Field label="Descrição">
              <input
                value={t.description}
                maxLength={100}
                placeholder="Ex.: 10 MIN DIÁRIO"
                onChange={(e) => setT({ ...t, description: e.target.value })}
              />
            </Field>
          </div>
          <table style={{ width: "100%", borderCollapse: "collapse", marginTop: 10, fontSize: 13 }}>
            <thead>
              <tr
                style={{
                  color: "var(--text-muted-fg)",
                  fontSize: 11,
                  textTransform: "uppercase",
                  textAlign: "left",
                }}
              >
                <th>Momento</th>
                <th>Tolerância</th>
                <th
                  style={{ textAlign: "center" }}
                  title="Se passar da tolerância, desconta a tolerância e conta só o que passou"
                >
                  Abater?
                </th>
              </tr>
            </thead>
            <tbody>
              {MOMENTS.map(([k, r, help]) => (
                <tr key={k}>
                  <td style={{ padding: "6px 0" }}>
                    <b>{r}</b>
                    <div style={{ fontSize: 11, color: "var(--text-muted-fg)" }}>{help}</div>
                  </td>
                  <td>
                    <input
                      type="number"
                      min={0}
                      max={240}
                      style={{ width: 90 }}
                      value={
                        t[k + "Minutes"] === null || t[k + "Minutes"] === undefined
                          ? ""
                          : String(t[k + "Minutes"])
                      }
                      onChange={(e) => setT({ ...t, [k + "Minutes"]: e.target.value })}
                    />{" "}
                    min
                  </td>
                  <td style={{ textAlign: "center" }}>
                    <input
                      type="checkbox"
                      checked={!!t[k + "Deduct"]}
                      onChange={(e) => setT({ ...t, [k + "Deduct"]: e.target.checked })}
                    />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <p style={{ margin: "8px 0 0", fontSize: 12.5, color: "var(--text-muted-fg)" }}>
            <b>Abater:</b> marcado = ao passar da tolerância, conta só o excedente (ex.: tolerância
            10, fez 15 → conta 5). Desmarcado = conta tudo (15).
          </p>
        </>
      ) : !error ? (
        <div className="msg-vazio">Carregando…</div>
      ) : null}
      <Notice text={error} />
    </Modal>
  );
}
