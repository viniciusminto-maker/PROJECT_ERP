/* EPI › Estoque: janelas de entrada, descarte e transporte */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { onlyActive } from "../../utils/ppe/materials";
import {
  defaultDisposalReason,
  disposalBody,
  disposalItems,
  employeeDisposalItems,
  entryItems,
  transportItems,
} from "../../utils/ppe/stock";
import type { Material, Possession, StockItem, SupportData } from "../../model/ppe";
import { MaterialPhoto } from "./MaterialPhoto";
import { WorkerSearch } from "./WorkerSearch";
import { WarehouseSelect } from "./WarehouseSelect";
import { footer } from "./dialogFooter";

export function Entry({
  supportData,
  warehouse,
  onClose,
  onDone,
}: {
  supportData: SupportData;
  warehouse: string;
  onClose: () => void;
  onDone: () => void;
}) {
  const toast = useToast();
  const [mats, setMats] = useState<Material[]>([]);
  const [a, setA] = useState(warehouse || (onlyActive(supportData)[0]?.code ?? "1"));
  const [q, setQ] = useState<Record<number, { qty: string; price: string }>>({});
  const [obs, setObs] = useState("");
  const [filter, setFilter] = useState("");
  useEffect(() => {
    ppeService
      .materials()
      .then((r) => setMats(r.filter((m) => m.controlsStock)))
      .catch(() => {});
  }, []);
  async function ok() {
    const items = entryItems(mats, q);
    if (!items.length) return toast("Informe a quantidade de pelo menos um item.", "erro");
    try {
      const r = await ppeService.stockEntry({ warehouse: a, items, notes: obs, adjustment: false });
      toast(r.message ?? "Entrada registrada.");
      onDone();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const v = filter.trim().toLowerCase();
  return (
    <Modal
      title="Entrada de estoque"
      isOpen
      width={760}
      onClose={onClose}
      footer={footer(onClose, "Dar entrada", () => void ok())}
    >
      <WarehouseSelect supportData={supportData} value={a} onChange={setA} />
      <input
        className="epi-filtro"
        value={filter}
        onChange={(e) => setFilter(e.target.value)}
        placeholder="Filtrar item"
        style={{ marginTop: 10, marginBottom: 0 }}
      />
      <div className="epi-lanc">
        {mats
          .filter((m) => !v || `${m.description} ${m.code}`.toLowerCase().includes(v))
          .map((m) => (
            <div key={m.id} className="epi-pl">
              <MaterialPhoto m={m} pq />
              <b>{m.description}</b>
              <small className="muted">{m.code}</small>
              <small className="muted">atual {m.stock}</small>
              <input
                type="number"
                min={0}
                placeholder="qtd"
                value={q[m.id]?.qty ?? ""}
                onChange={(e) =>
                  setQ({ ...q, [m.id]: { price: q[m.id]?.price ?? "", qty: e.target.value } })
                }
              />
              <input
                type="number"
                min={0}
                step="0.01"
                placeholder="R$ un."
                value={q[m.id]?.price ?? ""}
                onChange={(e) =>
                  setQ({ ...q, [m.id]: { qty: q[m.id]?.qty ?? "", price: e.target.value } })
                }
              />
            </div>
          ))}
      </div>
      <Field label="Observação (nota fiscal, fornecedor…)">
        <input value={obs} onChange={(e) => setObs(e.target.value)} />
      </Field>
    </Modal>
  );
}

export function Disposal({
  supportData,
  warehouse,
  onClose,
  onRegister,
}: {
  supportData: SupportData;
  warehouse: string;
  onClose: () => void;
  onRegister: (body: Record<string, unknown>) => void;
}) {
  const toast = useToast();
  const reasons = supportData.reasons.filter((m) => m.active && m.type === 3);
  const [a, setA] = useState(warehouse);
  const [items, setItems] = useState<StockItem[]>([]);
  const [q, setQ] = useState<Record<number, { qty: string; reason: string }>>({});
  const [person, setPerson] = useState<{ personId: number; name: string } | null>(null);
  const [obs, setObs] = useState("");
  // o item está com o colaborador: sai da posse dele e o estoque não muda (a lista é o que ele tem)
  const [fromEmployee, setFromEmployee] = useState(false);
  const [possession, setPossession] = useState<Possession[]>([]);
  useEffect(() => {
    ppeService
      .inventory(a)
      .then((r) => setItems(r.items ?? []))
      .catch(() => setItems([]));
  }, [a]);
  useEffect(() => {
    if (!fromEmployee || !person) return;
    ppeService
      .employee(person.personId)
      .then((r) => setPossession(r.possession ?? []))
      .catch(() => setPossession([]));
  }, [fromEmployee, person]);
  // só o que a pessoa escolhida tem (sem pessoa ou sem a opção, nada)
  const held = fromEmployee && person ? possession : [];
  const defaultReason = defaultDisposalReason(reasons);
  function chooseFromEmployee(v: boolean) {
    setFromEmployee(v);
    setQ({});
  }
  function ok() {
    if (!person) return toast("Escolha o responsável pelo descarte na lista.", "erro");
    const l = fromEmployee
      ? employeeDisposalItems(held, q, defaultReason)
      : disposalItems(items, q, defaultReason);
    if (!l.length) return toast("Informe a quantidade de pelo menos um item.", "erro");
    onRegister(
      disposalBody({ personId: person.personId, warehouse: a, notes: obs, items: l, fromEmployee }),
    );
  }
  const reasonSelect = (id: number) => (
    <select
      value={q[id]?.reason ?? defaultReason}
      onChange={(e) => setQ({ ...q, [id]: { qty: q[id]?.qty ?? "", reason: e.target.value } })}
    >
      {reasons.map((x) => (
        <option key={x.id} value={String(x.id)}>
          {x.description}
        </option>
      ))}
    </select>
  );
  return (
    <Modal
      title="Descarte de materiais"
      isOpen
      width={760}
      onClose={onClose}
      footer={footer(onClose, "Tirar foto e registrar", ok)}
    >
      <div className="fgrid">
        <WarehouseSelect supportData={supportData} value={a} onChange={setA} />
        <WorkerSearch
          label={
            fromEmployee
              ? "Colaborador que está com o item (nome ou crachá)"
              : "Responsável pelo descarte (nome ou crachá)"
          }
          value={person?.name}
          onChoose={(c) => {
            setPossession([]);
            setPerson({ personId: c.personId, name: c.name });
          }}
        />
      </div>
      <label className="ck">
        <input
          type="checkbox"
          checked={fromEmployee}
          onChange={(e) => chooseFromEmployee(e.target.checked)}
        />{" "}
        O item está com o colaborador (desgaste ou dano: sai da posse dele, o estoque não muda)
      </label>
      {fromEmployee ? (
        <div className="epi-lanc">
          {held.map((x) => (
            <div key={x.materialId} className="epi-pl">
              <MaterialPhoto m={x} pq />
              <b>{x.description}</b>
              <small className="muted">{x.caNumber ? "CA " + x.caNumber : ""}</small>
              <small className="muted">com ele {x.balance}</small>
              <input
                type="number"
                min={0}
                max={x.balance}
                placeholder="qtd"
                value={q[x.materialId]?.qty ?? ""}
                onChange={(e) =>
                  setQ({
                    ...q,
                    [x.materialId]: {
                      reason: q[x.materialId]?.reason ?? defaultReason,
                      qty: String(Math.min(Number(e.target.value) || 0, x.balance) || ""),
                    },
                  })
                }
              />
              {reasonSelect(x.materialId)}
            </div>
          ))}
          {!person ? <small className="muted">Escolha o colaborador.</small> : null}
          {person && !held.length ? (
            <small className="muted">Esta pessoa não está com nenhum item.</small>
          ) : null}
        </div>
      ) : null}
      <div className="epi-lanc" hidden={fromEmployee}>
        {items.map((m) => (
          <div key={m.id} className="epi-pl">
            <MaterialPhoto m={m} pq />
            <b>{m.description}</b>
            <small className="muted">{m.code}</small>
            <small className="muted">estoque {m.quantity}</small>
            <input
              type="number"
              min={0}
              placeholder="qtd"
              value={q[m.id]?.qty ?? ""}
              onChange={(e) =>
                setQ({
                  ...q,
                  [m.id]: { reason: q[m.id]?.reason ?? defaultReason, qty: e.target.value },
                })
              }
            />
            {reasonSelect(m.id)}
          </div>
        ))}
        {!items.length ? (
          <small className="muted">Nenhum material com estoque controlado.</small>
        ) : null}
      </div>
      <Field label="Observação">
        <input
          value={obs}
          onChange={(e) => setObs(e.target.value)}
          placeholder="Ex.: destinado à coleta de resíduos"
        />
      </Field>
      <small className="muted">
        Depois vem a foto do responsável (conferida com o cadastro) e a do item descartado — ou a
        sua senha — e a assinatura. Sai o termo de descarte.
      </small>
    </Modal>
  );
}

export function Transport({
  supportData,
  onClose,
  onRegister,
}: {
  supportData: SupportData;
  onClose: () => void;
  onRegister: (body: Record<string, unknown>) => void;
}) {
  const toast = useToast();
  const [mats, setMats] = useState<Material[]>([]);
  const [origin, setOrigin] = useState(onlyActive(supportData)[0]?.code ?? "1");
  const [destination, setDestination] = useState("");
  const [person, setPerson] = useState<{ personId: number; name: string } | null>(null);
  const [q, setQ] = useState<Record<number, string>>({});
  useEffect(() => {
    ppeService
      .materials()
      .then((r) => setMats(r.filter((m) => m.controlsStock)))
      .catch(() => {});
  }, []);
  function ok() {
    const items = transportItems(mats, q);
    if (!destination || destination === origin)
      return toast("Escolha um destino diferente da origem.", "erro");
    if (!items.length) return toast("Informe a quantidade de pelo menos um item.", "erro");
    if (!person) return toast("Escolha o transportador na lista.", "erro");
    onRegister({
      type: "TRANSFER",
      personId: person.personId,
      warehouse: origin,
      destinationWarehouse: destination,
      items,
    });
  }
  return (
    <Modal
      title="Transporte de materiais"
      isOpen
      width={760}
      onClose={onClose}
      footer={footer(onClose, "Tirar foto e registrar", ok)}
    >
      <div className="fgrid">
        <WarehouseSelect
          supportData={supportData}
          value={origin}
          onChange={setOrigin}
          label="Origem"
        />
        <WarehouseSelect
          supportData={supportData}
          value={destination}
          onChange={setDestination}
          label="Destino"
          empty
        />
      </div>
      <WorkerSearch
        label="Transportador (nome ou crachá)"
        value={person?.name}
        onChoose={(c) => setPerson({ personId: c.personId, name: c.name })}
      />
      <div className="epi-lanc">
        {mats.map((m) => (
          <div key={m.id} className="epi-pl">
            <MaterialPhoto m={m} pq />
            <b>{m.description}</b>
            <small className="muted">{m.code}</small>
            <small className="muted">estoque {m.stock}</small>
            <input
              type="number"
              min={0}
              placeholder="qtd"
              value={q[m.id] ?? ""}
              onChange={(e) => setQ({ ...q, [m.id]: e.target.value })}
            />
          </div>
        ))}
      </div>
    </Modal>
  );
}
