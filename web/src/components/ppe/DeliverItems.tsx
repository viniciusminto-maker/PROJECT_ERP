/* EPI › Entregar e devolver: entrega (requisições pendentes, estoque de saída, itens, motivo e confirmação) */
import { ppeService } from "../../service/ppe";
import { Field } from "../common/Field";
import { formatDateTimeBr, errorText } from "../../utils/format";
import { QuestionDialog } from "../timesheet/Dialogs";
import { balanceIn } from "../../utils/ppe/materials";
import { warehouseCoverage } from "../../utils/ppe/delivery";
import type { Material, PersonData, SupportData } from "../../model/ppe";
import { ChooseStock } from "./ChooseStock";
import { Confirmation } from "./Confirmation";
import { MaterialPhoto, TagCA } from "./MaterialPhoto";
import { Result } from "./Result";
import { useDeliverItems } from "./useDeliverItems";

type Delivery = ReturnType<typeof useDeliverItems>;

export function DeliverItems({
  D,
  supportData,
  register,
  onChanged,
}: {
  D: PersonData;
  supportData: SupportData;
  register: (c: Record<string, unknown>, name: string) => void;
  onChanged: () => void;
}) {
  const d = useDeliverItems(D, supportData, register, onChanged);
  const { tried, reason, setReason, reasons, requestOnly, deliver } = d;
  const { isPending, setIsPending, finishPending, end, setEnd, question, setQuestion } = d;

  return (
    <>
      {d.pendingItem.length ? <PendingRequests d={d} onChanged={onChanged} /> : null}
      <StockPicker d={d} />
      {!d.rows.length ? (
        <div className="aviso info">
          <i className="ti ti-info-circle" />
          <span>
            O cargo <b>{D.employee.jobTitle || "—"}</b> ainda não tem perfil de materiais. Adicione
            os itens abaixo (ou monte o perfil em <b>EPI › Perfis por cargo</b>).
          </span>
        </div>
      ) : null}
      <DeliveryRows d={d} />
      <AddItem d={d} />
      <div className="epi-rodape">
        <Field label="Motivo" empty={tried && !reason}>
          <select value={reason} onChange={(e) => setReason(e.target.value)}>
            <option value="">— escolha o motivo —</option>
            {reasons.map((m) => (
              <option key={m.id} value={String(m.id)}>
                {m.description}
              </option>
            ))}
          </select>
        </Field>
        <button
          className="btn ghost"
          onClick={requestOnly}
          title="Grava a requisição para entregar depois (aparece aqui e em Movimentos)"
        >
          <i className="ti ti-clipboard-plus" /> Só montar a requisição
        </button>
        <button className="btn primary epi-grande" onClick={deliver}>
          <i className="ti ti-camera" /> Entregar selecionados
        </button>
      </div>

      {isPending?.passo === "estoque" ? (
        <ChooseStock
          id={isPending.id}
          supportData={supportData}
          current={isPending.warehouse}
          onCancel={() => setIsPending(null)}
          onChoose={(a) => setIsPending({ ...isPending, warehouse: a, passo: "conf" })}
        />
      ) : null}
      {isPending?.passo === "conf" ? (
        <Confirmation
          title="Entregar requisição"
          onCancel={() => setIsPending(null)}
          onReady={(c) => void finishPending(c)}
        />
      ) : null}
      <Result r={end} onClose={() => setEnd(null)} />
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}

/** requisições aguardando entrega: entregar agora ou cancelar */
function PendingRequests({ d, onChanged }: { d: Delivery; onChanged: () => void }) {
  const { toast, pendingItem, warehouse, activeList, setIsPending, setQuestion } = d;
  return (
    <div className="epi-pend">
      <b>
        <i className="ti ti-clipboard-list" /> Requisições aguardando entrega
      </b>
      {pendingItem.map((x) => (
        <div key={x.id} className="epi-pend-l">
          <span>
            <b>{x.code}</b> · {x.items}
            <small>{formatDateTimeBr(x.createdAt)}</small>
          </span>
          <button
            className="btn primary mini"
            onClick={() =>
              setIsPending({
                id: x.id,
                warehouse:
                  warehouse || (activeList.length === 1 ? (activeList[0]?.code ?? "") : ""),
                passo: activeList.length > 1 ? "estoque" : "conf",
              })
            }
          >
            <i className="ti ti-camera" /> Entregar agora
          </button>
          <button
            className="btn ghost mini"
            title="Cancelar"
            onClick={() =>
              setQuestion({
                title: "Cancelar requisição",
                text: "Cancelar esta requisição pendente?",
                ok: "Cancelar requisição",
                danger: true,
                action: () =>
                  ppeService
                    .cancelMovement(x.id)
                    .then(onChanged)
                    .catch((e: unknown) => toast(errorText(e), "erro")),
              })
            }
          >
            <i className="ti ti-x" />
          </button>
        </div>
      ))}
    </div>
  );
}

/** de qual estoque sai: cada almoxarifado mostra quantos itens marcados ele atende */
function StockPicker({ d }: { d: Delivery }) {
  const { tried, warehouse, setWarehouse, activeList, controlled, mat } = d;
  return (
    <div className={"epi-estoques" + (tried && !warehouse ? " campo-vazio" : "")}>
      <b>
        <i className="ti ti-building-warehouse" /> De qual estoque sai?
      </b>
      <div>
        {activeList.length ? (
          activeList.map((a) => {
            const { ok, absence } = warehouseCoverage(controlled, mat, a.code);
            return (
              <button
                type="button"
                key={a.code}
                className={(warehouse === a.code ? "on" : "") + (absence ? " falta" : "")}
                onClick={() => setWarehouse(a.code)}
              >
                <span>{a.description}</span>
                <small>
                  {controlled.length ? `atende ${ok} de ${controlled.length} item(ns)` : ""}
                </small>
              </button>
            );
          })
        ) : (
          <small className="muted">
            Cadastre um almoxarifado em EPI › Estoque › Almoxarifados.
          </small>
        )}
      </div>
    </div>
  );
}

/** itens da entrega (marcados, quantidade e saldo no estoque escolhido) */
function DeliveryRows({ d }: { d: Delivery }) {
  const { rows, state, sel, setSel, warehouse, activeList } = d;
  return (
    <div className="epi-itens">
      {rows.map((x) => {
        const s = state(x.materialId, x.initiallyChecked, x.quantity);
        const set = (p: Partial<typeof s>) => setSel({ ...sel, [x.materialId]: { ...s, ...p } });
        const m = x.m ?? ({} as Partial<Material>);
        const q = Number(s.qty) || 1;
        const nStock = warehouse ? balanceIn(m, warehouse) : (m.stock ?? 0);
        const byStock = activeList
          .map((a) => `${a.description}: ${balanceIn(m, a.code)}`)
          .join(" · ");
        return (
          <label
            key={x.materialId}
            className={"epi-item" + (x.situation.startsWith("troca vencida") ? " vencida" : "")}
          >
            <input
              type="checkbox"
              checked={s.checked}
              onChange={(e) => set({ checked: e.target.checked })}
            />
            <MaterialPhoto m={{ ...m, id: x.materialId }} />
            <div className="epi-item-tx">
              <b>{m.description ?? ""}</b>
              <small>
                {m.caNumber ? (
                  <>
                    <TagCA m={m} />{" "}
                  </>
                ) : null}
                {x.situation}
                {x.replacementDays ? ` · troca a cada ${x.replacementDays} dias` : ""}
              </small>
              {m.controlsStock !== false ? (
                <span
                  className={"epi-saldo" + (warehouse ? (nStock >= q ? " ok" : " falta") : "")}
                  title={byStock}
                >
                  {warehouse ? `neste estoque: ${nStock}` : `total ${nStock}`}
                </span>
              ) : null}
            </div>
            <input
              type="number"
              min={1}
              value={s.qty}
              onChange={(e) => set({ qty: e.target.value })}
              className="epi-qtd"
              title="Quantidade"
            />
          </label>
        );
      })}
    </div>
  );
}

/** adicionar outro item à entrega (busca no catálogo) */
function AddItem({ d }: { d: Delivery }) {
  const { search, setSearch, matches, rows, extra, setExtra, catalog } = d;
  return (
    <div className="epi-add">
      <i className="ti ti-plus" />
      <input
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        placeholder="Adicionar outro item (nome, código ou CA)"
        autoComplete="off"
      />
      {search.trim() ? (
        <div className="epi-sug">
          {matches.length ? (
            matches.map((m) => (
              <button
                type="button"
                key={m.id}
                onClick={() => {
                  if (!rows.some((l) => l.materialId === m.id)) setExtra([...extra, m]);
                  setSearch("");
                }}
              >
                <MaterialPhoto m={m} pq />
                <span>
                  <b>{m.description}</b>
                  <small>
                    {m.code}
                    {m.caNumber ? " · CA " + m.caNumber : ""} · estoque {m.stock ?? 0}
                  </small>
                </span>
              </button>
            ))
          ) : (
            <div className="vazio">
              {catalog ? "Nada encontrado. Cadastre em EPI › Materiais." : "Carregando…"}
            </div>
          )}
        </div>
      ) : null}
    </div>
  );
}
