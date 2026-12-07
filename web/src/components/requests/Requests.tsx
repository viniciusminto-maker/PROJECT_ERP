/*
 * Rotinas › Solicitações do app: pedidos do colaborador pelo Espelho do app (marcação esquecida, abono, atestado com
 * foto). Aprovar aplica pelo próprio tratamento (justificativa obrigatória, recálculo e log); recusar exige o motivo,
 * que o colaborador vê no app.
 */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { useRequests } from "./useRequests";
import { Card } from "./RequestCard";

export function Requests() {
  const { status, setStatus, q, setQ, setSearch, data, opt, msg, photo, setPhoto, load } =
    useRequests();
  return (
    <>
      <PageHeader
        title="Solicitações do app"
        text="Pedidos feitos pelo colaborador no Espelho do app: marcação esquecida, abono e atestado com foto. Aprovar lança pelo tratamento (com justificativa e recálculo); recusar avisa o colaborador com o motivo."
      />
      <div className="rel-filtros">
        <div className="linha">
          <Field label="Situação">
            <select value={status} onChange={(e) => setStatus(e.target.value)}>
              {[
                ["PENDING", `Pendentes (${data?.pending ?? 0})`],
                ["APPROVED", "Aprovadas"],
                ["REJECTED", "Recusadas"],
                ["CANCELLED", "Canceladas"],
                ["ALL", "Todas"],
              ].map(([v, t]) => (
                <option key={v} value={v}>
                  {t}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Colaborador">
            <input
              value={q}
              placeholder="nome ou crachá"
              onChange={(e) => setQ(e.target.value)}
              onKeyDown={(e) => e.key === "Enter" && setSearch(q.trim())}
            />
          </Field>
          <div className="acoes">
            <button className="btn primary" onClick={() => setSearch(q.trim())}>
              <i className="ti ti-search" /> Filtrar
            </button>
          </div>
        </div>
      </div>
      <Notice text={msg} />
      {!data && !msg ? <div className="empty-state">Carregando…</div> : null}
      <div className="solic-lista">
        {data?.items.map((x) => (
          <Card key={x.id} x={x} opt={opt} onDone={load} onPhoto={setPhoto} />
        ))}
        {data && !data.items.length ? (
          <div className="panel-card">
            <div className="empty-state">Nenhuma solicitação aqui.</div>
          </div>
        ) : null}
      </div>
      <Modal title="Foto do atestado" isOpen={!!photo} onClose={() => setPhoto(null)}>
        {photo ? <img src={photo} alt="Foto do atestado" className="foto-grande" /> : null}
      </Modal>
    </>
  );
}
