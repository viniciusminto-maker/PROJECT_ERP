/* ---------- inventário: conta o que está na prateleira -> estoque do almoxarifado = contado -> termo ---------- */
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateTimeBr } from "../../utils/format";
import { Modal } from "../common/Modal";
import { diffClass, diffText, inventoryDiff } from "../../utils/ppe/stock";
import type { SupportData } from "../../model/ppe";
import { MaterialPhoto } from "./MaterialPhoto";
import { WarehouseSelect } from "./WarehouseSelect";
import { footer } from "./dialogFooter";
import { useInventory, type InventoryHistory } from "./useInventory";

export function Inventory({
  supportData,
  initialWarehouse,
  onBack,
}: {
  supportData: SupportData;
  initialWarehouse: string;
  onBack: () => void;
}) {
  const {
    toast,
    warehouse,
    setWarehouse,
    data,
    counter,
    setCounter,
    obs,
    setObs,
    filter,
    setFilter,
    confirmOpen,
    setConfirmOpen,
    end,
    setEnd,
    name,
    counted,
    withDiff,
    finish,
    term,
  } = useInventory(supportData, initialWarehouse);
  const v = filter.trim().toLowerCase();
  return (
    <>
      <PageHeader
        title={`Inventário — ${name}`}
        text="Cada almoxarifado tem o seu inventário: conte o que está na prateleira, o estoque deste almoxarifado é ajustado ao contado e sai o termo"
      >
        <button className="btn ghost epi-voltar" onClick={onBack}>
          <i className="ti ti-arrow-left" /> Estoque
        </button>
        <button
          className="btn primary"
          onClick={() =>
            counted.length
              ? setConfirmOpen(true)
              : toast("Digite a quantidade contada de pelo menos um item.", "erro")
          }
        >
          <i className="ti ti-checks" /> Concluir inventário
        </button>
      </PageHeader>
      <div className="panel-card">
        <div className="fgrid">
          <WarehouseSelect supportData={supportData} value={warehouse} onChange={setWarehouse} />
          <Field label="Observação" style={{ gridColumn: "span 2" }}>
            <input
              value={obs}
              onChange={(e) => setObs(e.target.value)}
              placeholder="Ex.: inventário mensal de outubro"
            />
          </Field>
        </div>
        <div
          style={{
            display: "flex",
            gap: 8,
            flexWrap: "wrap",
            alignItems: "center",
            margin: "12px 0",
          }}
        >
          <input
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
            placeholder="Filtrar item"
            style={{ maxWidth: 320 }}
          />
          <button
            className="btn ghost mini"
            title="Copia a quantidade do sistema para os itens ainda não contados"
            onClick={() =>
              setCounter(
                Object.fromEntries(
                  (data?.items ?? []).map((m) => [m.id, counter[m.id] ?? String(m.quantity)]),
                ),
              )
            }
          >
            Preencher vazios com o do sistema
          </button>
          <small className="muted">
            {counted.length ? `${counted.length} contado(s) · ${withDiff} com diferença` : ""}
          </small>
        </div>
        <div className="rolagem">
          <table className="data-table epi-inv">
            <thead>
              <tr>
                <th />
                <th>Material</th>
                <th>No sistema</th>
                <th>Contado</th>
                <th>Diferença</th>
              </tr>
            </thead>
            <tbody>
              {(data?.items ?? [])
                .filter(
                  (m) =>
                    !v ||
                    `${m.description} ${m.code} ${m.caNumber ?? ""}`.toLowerCase().includes(v),
                )
                .map((m) => {
                  const c = counter[m.id] ?? "";
                  const diff = inventoryDiff(c, m.quantity);
                  return (
                    <tr key={m.id}>
                      <td>
                        <MaterialPhoto m={m} pq />
                      </td>
                      <td>
                        <b>{m.description}</b>
                        <br />
                        <small className="muted">
                          {m.code}
                          {m.caNumber ? " · CA " + m.caNumber : ""}
                        </small>
                      </td>
                      <td>{m.quantity}</td>
                      <td>
                        <input
                          type="number"
                          min={0}
                          className="epi-qtd"
                          placeholder="—"
                          value={c}
                          onChange={(e) => setCounter({ ...counter, [m.id]: e.target.value })}
                        />
                      </td>
                      <td className={diffClass(diff)}>{diffText(diff)}</td>
                    </tr>
                  );
                })}
              {data && !data.items.length ? (
                <tr>
                  <td colSpan={5}>Nenhum material com estoque controlado.</td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
        <small className="muted">
          Item em branco não entra na contagem (o estoque dele fica como está).
        </small>
      </div>
      <InventoryHistoryTable name={name} history={data?.history} term={term} />
      <Modal
        title="Concluir inventário"
        isOpen={confirmOpen}
        width={560}
        onClose={() => setConfirmOpen(false)}
        footer={footer(
          () => setConfirmOpen(false),
          "Concluir e gerar o termo",
          () => void finish(),
        )}
      >
        <p style={{ margin: 0 }}>
          {counted.length} item(ns) contado(s) em <b>{name}</b>
          {withDiff ? (
            <>
              , <b>{withDiff}</b> com diferença: o estoque deste almoxarifado passa a ser o contado.
            </>
          ) : (
            ", sem diferença."
          )}
        </p>
      </Modal>
      <Modal
        title="Inventário concluído"
        isOpen={!!end}
        width={560}
        onClose={() => setEnd(null)}
        footer={
          <>
            <button className="btn ghost" onClick={() => setEnd(null)}>
              Fechar
            </button>
            <button
              className="btn primary"
              onClick={() => {
                const id = end?.id ?? 0;
                setEnd(null);
                void term(id);
              }}
            >
              Abrir o termo
            </button>
          </>
        }
      >
        <div className="epi-ok">
          <i className="ti ti-circle-check" />
          <p>{end?.text}</p>
        </div>
      </Modal>
    </>
  );
}

/** inventários já feitos no almoxarifado, com o termo de cada um */
function InventoryHistoryTable({
  name,
  history,
  term,
}: {
  name: string;
  history: InventoryHistory[] | undefined;
  term: (id: number) => Promise<unknown>;
}) {
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-history" /> Inventários de {name}
      </h3>
      <div className="rolagem">
        <table className="data-table">
          <thead>
            <tr>
              <th>Código</th>
              <th>Quando</th>
              <th>Por</th>
              <th>Itens</th>
              <th>Diferenças</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {(history ?? []).map((h) => (
              <tr key={h.id}>
                <td>
                  <b>{h.code}</b>
                  {h.notes ? (
                    <>
                      <br />
                      <small className="muted">{h.notes}</small>
                    </>
                  ) : null}
                </td>
                <td>{formatDateTimeBr(h.createdAt)}</td>
                <td>
                  <small>{h.createdBy}</small>
                </td>
                <td>{h.itemCount}</td>
                <td>
                  {h.divergentCount ? (
                    <span className="tag laranja">
                      {h.divergentCount} item(ns) · {h.difference > 0 ? "+" : ""}
                      {h.difference}
                    </span>
                  ) : (
                    <span className="tag verde">nenhuma</span>
                  )}
                </td>
                <td>
                  <button className="btn ghost mini" onClick={() => void term(h.id)}>
                    <i className="ti ti-file-type-pdf" /> Termo
                  </button>
                </td>
              </tr>
            ))}
            {history && !history.length ? (
              <tr>
                <td colSpan={6}>Nenhum inventário ainda neste almoxarifado.</td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>
    </div>
  );
}
