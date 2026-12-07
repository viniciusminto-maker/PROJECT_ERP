/* EPI › Entregar e devolver: a pessoa aberta (cabeçalho, modos e o histórico de movimentos) */
import { Notice } from "../common/Notice";
import { formatDateTimeBr, errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { movementStatusLabel, movementTypeLabel, statusColor } from "../../utils/ppe/materials";
import type { PersonMovement, SupportData } from "../../model/ppe";
import { DeliverItems } from "./DeliverItems";
import { ReturnItems } from "./ReturnItems";
import { openTerm } from "./files";
import { useDeliveryPerson } from "./useDeliveryPerson";

const MODES = [
  ["deliver", "ti-package-export", "Entregar"],
  ["return", "ti-package-import", "Devolver"],
  ["history", "ti-history", "Histórico"],
] as const;
export function DeliveryPerson({ pk, supportData }: { pk: number; supportData: SupportData }) {
  const { D, error, mode, changeMode, photo, reload, register, element } = useDeliveryPerson(pk);

  if (error) return <Notice text={error} type="warn" />;
  if (!D) return <div className="empty-state">Carregando…</div>;
  const c = D.employee;
  return (
    <div className="panel-card epi-pessoa">
      <div className="epi-pessoa-cab">
        <div className="epi-av">
          {photo ? <img src={photo} alt="" /> : <i className="ti ti-user" />}
        </div>
        <div>
          <h3>{c.name}</h3>
          <small>
            Crachá {c.badge} · {c.jobTitle || "sem cargo"} · {c.company || ""}
          </small>
          {c.hasFace ? (
            <span className="tag verde">
              <i className="ti ti-face-id" /> face cadastrada
            </span>
          ) : (
            <span
              className="tag laranja"
              title="Sem face cadastrada o termo sai com a foto, mas sem a conferência do rosto"
            >
              <i className="ti ti-face-id-error" /> sem face cadastrada
            </span>
          )}
        </div>
        <div className="epi-modos" role="tablist">
          {MODES.map(([m, ic, l]) => (
            <button
              key={m}
              role="tab"
              aria-selected={mode === m}
              className={mode === m ? "on" : ""}
              onClick={() => changeMode(m)}
            >
              <i className={"ti " + ic} /> {l}
            </button>
          ))}
        </div>
      </div>
      {mode === "history" ? (
        <PersonHistory h={D.history} />
      ) : mode === "return" ? (
        <ReturnItems D={D} supportData={supportData} register={register} />
      ) : (
        <DeliverItems D={D} supportData={supportData} register={register} onChanged={reload} />
      )}
      {element}
    </div>
  );
}

function PersonHistory({ h }: { h: PersonMovement[] }) {
  const toast = useToast();
  if (!h.length) return <div className="empty-state">Nenhum movimento ainda.</div>;
  return (
    <div className="rolagem">
      <table className="data-table">
        <thead>
          <tr>
            <th>Quando</th>
            <th>Movimento</th>
            <th>Itens</th>
            <th>Rosto</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {h.map((x) => (
            <tr key={x.id}>
              <td>{formatDateTimeBr(x.completedAt || x.createdAt)}</td>
              <td>
                <b>{x.code}</b>{" "}
                <span className={"tag" + statusColor(x.status)}>
                  {movementTypeLabel(x.type)} · {movementStatusLabel(x.status)}
                </span>
              </td>
              <td>{x.items}</td>
              <td>{x.faceSimilarity != null ? x.faceSimilarity + "%" : "—"}</td>
              <td>
                {x.completedAt ? (
                  <button
                    className="btn ghost mini"
                    onClick={() =>
                      openTerm(x.id).catch((e: unknown) => toast(errorText(e), "erro"))
                    }
                  >
                    <i className="ti ti-file-type-pdf" /> Termo
                  </button>
                ) : null}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
