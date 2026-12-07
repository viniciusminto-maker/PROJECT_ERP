/* Escolha do almoxarifado (só os ativos) */
import { Field } from "../common/Field";
import { onlyActive } from "../../utils/ppe/materials";
import type { SupportData } from "../../model/ppe";

export function WarehouseSelect({
  supportData,
  value,
  onChange,
  label = "Almoxarifado",
  empty,
}: {
  supportData: SupportData;
  value: string;
  onChange: (v: string) => void;
  label?: string;
  empty?: boolean;
}) {
  return (
    <Field label={label}>
      <select value={value} onChange={(e) => onChange(e.target.value)}>
        {empty ? <option value="">— escolha —</option> : null}
        {onlyActive(supportData).map((a) => (
          <option key={a.code} value={a.code}>
            {a.code} — {a.description}
          </option>
        ))}
      </select>
    </Field>
  );
}
