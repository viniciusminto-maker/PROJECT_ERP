/* EPI › Entregar e devolver: devolução dos itens que a pessoa tem */
import { useState } from "react";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { useToast } from "../common/Toast";
import { onlyActive } from "../../utils/ppe/materials";
import type { PersonData, SupportData } from "../../model/ppe";
import { MaterialPhoto } from "./MaterialPhoto";

export function ReturnItems({
  D,
  supportData,
  register,
}: {
  D: PersonData;
  supportData: SupportData;
  register: (c: Record<string, unknown>, name: string) => void;
}) {
  const toast = useToast();
  const [sel, setSel] = useState<Record<number, { checked: boolean; qty: string; reason: string }>>(
    () =>
      Object.fromEntries(
        D.possession.map((x) => [
          x.materialId,
          { checked: false, qty: String(x.balance), reason: "" },
        ]),
      ),
  );
  const [warehouse, setWarehouse] = useState("");
  const [tried, setTried] = useState(false);
  const reasons = supportData.reasons.filter((m) => m.active && m.type !== 0);
  if (!D.possession.length)
    return <div className="empty-state">Esta pessoa não está com nenhum item.</div>;
  function go() {
    const checkedItems = D.possession.filter((x) => sel[x.materialId]?.checked);
    if (!checkedItems.length) return toast("Marque o que está sendo devolvido.", "erro");
    setTried(true);
    if (checkedItems.some((x) => !sel[x.materialId]?.reason) || !warehouse)
      return toast("Escolha o motivo de cada item e o almoxarifado.", "erro");
    register(
      {
        type: "RETURN",
        personId: D.employee.personId,
        warehouse,
        items: checkedItems.map((x) => ({
          materialId: x.materialId,
          quantity: Number(sel[x.materialId]?.qty) || 1,
          reasonId: Number(sel[x.materialId]?.reason),
        })),
      },
      "Devolução",
    );
  }
  return (
    <>
      <div className="epi-itens">
        {D.possession.map((x) => {
          const s = sel[x.materialId] ?? { checked: false, qty: "1", reason: "" };
          const set = (p: Partial<typeof s>) => setSel({ ...sel, [x.materialId]: { ...s, ...p } });
          return (
            <label key={x.materialId} className="epi-item">
              <input
                type="checkbox"
                checked={s.checked}
                onChange={(e) => set({ checked: e.target.checked })}
              />
              <MaterialPhoto m={x} />
              <div className="epi-item-tx">
                <b>{x.description}</b>
                <small>
                  {x.caNumber ? "CA " + x.caNumber + " · " : ""}em mãos: {x.balance}
                  {x.lastDelivery ? " · recebeu em " + formatDateBr(x.lastDelivery) : ""}
                </small>
              </div>
              <input
                type="number"
                min={1}
                max={x.balance}
                value={s.qty}
                onChange={(e) => set({ qty: e.target.value })}
                className="epi-qtd"
                title="Quantidade devolvida"
              />
              <select
                value={s.reason}
                onChange={(e) => set({ reason: e.target.value })}
                className={tried && s.checked && !s.reason ? "campo-vazio" : ""}
              >
                <option value="">— escolha o motivo —</option>
                {reasons.map((m) => (
                  <option key={m.id} value={String(m.id)}>
                    {m.description}
                  </option>
                ))}
              </select>
            </label>
          );
        })}
      </div>
      <div className="epi-rodape">
        <Field label="Almoxarifado" empty={tried && !warehouse}>
          <select value={warehouse} onChange={(e) => setWarehouse(e.target.value)}>
            <option value="">— escolha o almoxarifado —</option>
            {onlyActive(supportData).map((a) => (
              <option key={a.code} value={a.code}>
                {a.code} — {a.description}
              </option>
            ))}
          </select>
        </Field>
        <button className="btn primary epi-grande" onClick={go}>
          <i className="ti ti-camera" /> Devolver selecionados
        </button>
      </div>
    </>
  );
}
