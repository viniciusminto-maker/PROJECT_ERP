/* <option>s de uma lista de apoio da Manutenção geral ("código – nome") */
import type { MaintenanceItem as Item } from "../../utils/routines/maintenance";

export const optionsOf = (l: Item[]) =>
  l.map((x) => (
    <option key={x.id} value={String(x.id)}>
      {x.code != null ? `${x.code} – ` : ""}
      {x.label}
    </option>
  ));
