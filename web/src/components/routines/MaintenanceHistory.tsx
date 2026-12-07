/* Manutenção geral › Histórico: quem foi alterado e DESFAZER */
import { useEffect, useState } from "react";
import { routinesService } from "../../service/routines";
import { formatDateBr, formatDateTimeBr, errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { QuestionDialog, type Question } from "../timesheet/Dialogs";

export function MaintenanceHistory() {
  const toast = useToast();
  const [items, setItems] = useState<Array<{
    sequence: number;
    when: string;
    who?: string | null;
    option: string;
    to?: string | null;
    reverted?: boolean;
    revertedAt?: string | null;
    personCount: number;
    canUndo?: boolean;
  }> | null>(null);
  const [error, setError] = useState("");
  const [viewing, setViewing] = useState<{
    seq: number;
    l: Array<{
      name: string;
      payrollCode?: string | null;
      from?: string | null;
      to?: string | null;
    }>;
  } | null>(null);
  const [question, setQuestion] = useState<Question | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    routinesService
      .maintenanceHistory<NonNullable<typeof items>>()
      .then((r) => setItems(r ?? []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (error) return <div className="aviso">{error}</div>;
  if (!items) return <div className="empty-state">Carregando…</div>;
  if (!items.length)
    return (
      <div className="panel-card">
        <div className="empty-state">Nenhuma manutenção geral feita ainda.</div>
      </div>
    );
  return (
    <div className="panel-card">
      <table className="data-table">
        <thead>
          <tr>
            <th>Nº</th>
            <th>Quando</th>
            <th>Quem</th>
            <th>Alteração</th>
            <th>Colaboradores</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {items.map((x) => (
            <tr key={x.sequence} className={x.reverted ? "mg-desl" : ""}>
              <td className="cod">{x.sequence}</td>
              <td>{formatDateTimeBr(x.when)}</td>
              <td>{x.who || "—"}</td>
              <td>
                <b>{x.option}</b>
                {x.to ? " → " + x.to : ""}
                {x.reverted ? (
                  <>
                    {" "}
                    <span className="tag">
                      desfeita {x.revertedAt ? formatDateBr(x.revertedAt) : ""}
                    </span>
                  </>
                ) : null}
              </td>
              <td>
                <button
                  className="tag azul tag-baixar"
                  title="Ver quem foi alterado"
                  onClick={() =>
                    routinesService
                      .maintenanceHistoryPersons<NonNullable<typeof viewing>["l"]>(x.sequence)
                      .then((r) => setViewing({ seq: x.sequence, l: r ?? [] }))
                      .catch((e: unknown) => toast(errorText(e), "erro"))
                  }
                >
                  <i className="ti ti-users" /> {x.personCount}
                </button>
              </td>
              <td className="acoes">
                {x.canUndo ? (
                  <button
                    className="btn ghost sm"
                    onClick={() =>
                      setQuestion({
                        title: "Desfazer manutenção",
                        text: `Voltar o valor anterior de todos os colaboradores da manutenção nº ${x.sequence}? Lançamentos de férias/afastamento/desligamento dela ficam como excluídos (não somem do histórico).`,
                        ok: "Desfazer",
                        danger: true,
                        action: () =>
                          routinesService
                            .undoMaintenance(x.sequence)
                            .then((r) => {
                              toast(r.message ?? "Desfeita.");
                              setN((k) => k + 1);
                            })
                            .catch((e: unknown) => toast(errorText(e), "erro")),
                      })
                    }
                  >
                    <i className="ti ti-arrow-back-up" /> Desfazer
                  </button>
                ) : null}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      <Modal
        title={`Manutenção nº ${viewing?.seq ?? ""}`}
        isOpen={!!viewing}
        onClose={() => setViewing(null)}
        width={640}
        footer={
          <button className="btn primary" onClick={() => setViewing(null)}>
            Fechar
          </button>
        }
      >
        <div style={{ maxHeight: 360, overflow: "auto" }}>
          <table className="data-table">
            <thead>
              <tr>
                <th>Colaborador</th>
                <th>Folha</th>
                <th>Antes</th>
                <th>Depois</th>
              </tr>
            </thead>
            <tbody>
              {(viewing?.l ?? []).map((y, i) => (
                <tr key={i}>
                  <td>{y.name}</td>
                  <td>{y.payrollCode}</td>
                  <td>{y.from ?? "—"}</td>
                  <td>{y.to ?? "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Modal>
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </div>
  );
}
