/* Manutenção geral › campo do novo valor, conforme o tipo do que será alterado */
import { Field } from "../common/Field";
import {
  list,
  type MaintenanceOption as Option,
  type SupportData,
} from "../../utils/routines/maintenance";
import { optionsOf } from "./maintenanceOptions";

export function ValueField({
  option: o,
  supportData,
  v,
  setV,
}: {
  option: Option;
  supportData: SupportData;
  v: Record<string, string>;
  setV: (v: Record<string, string>) => void;
}) {
  const m = (k: string, x: string) => setV({ ...v, [k]: x });
  const value = (caption: string, placeholder?: string) => (
    <Field label={caption}>
      <input
        value={v.value ?? ""}
        placeholder={placeholder}
        onChange={(e) => m("value", e.target.value)}
      />
    </Field>
  );
  if (o.type === "reference")
    return (
      <Field label="Novo valor">
        <select value={v.value ?? ""} onChange={(e) => m("value", e.target.value)}>
          <option value="">— escolha —</option>
          {optionsOf(list(supportData, o.list))}
        </select>
      </Field>
    );
  if (o.type === "workday")
    return (
      <>
        <Field label={o.code === 9 ? "Novo horário" : "Nova escala"}>
          <select value={v.value ?? ""} onChange={(e) => m("value", e.target.value)}>
            <option value="">— escolha —</option>
            {optionsOf(list(supportData, o.list))}
          </select>
        </Field>
        <Field label="A partir de">
          <input type="date" value={v.since ?? ""} onChange={(e) => m("since", e.target.value)} />
        </Field>
        <small className="muted" style={{ color: "var(--text-muted-fg)" }}>
          Entra na linha do tempo da jornada de cada um (como no cadastro); antes dessa data
          continua o que estava.
        </small>
      </>
    );
  if (o.type === "category")
    return (
      <Field label="Novo tipo">
        <select value={v.value ?? "0"} onChange={(e) => m("value", e.target.value)}>
          <option value="0">Mensalista</option>
          <option value="1">Horista</option>
          <option value="2">Estagiário</option>
          <option value="3">Professor</option>
        </select>
      </Field>
    );
  if (o.type === "minutes")
    return value(
      `${o.code === 12 ? "Base de horas por mês" : "Horas in itinere por dia"} (HH:MM)`,
      o.code === 12 ? "220:00" : "00:30",
    );
  if (o.type === "boolean" || o.type === "face")
    return (
      <Field label="Novo valor">
        <select value={v.value ?? "true"} onChange={(e) => m("value", e.target.value)}>
          <option value="true">Sim</option>
          <option value="false">Não</option>
        </select>
      </Field>
    );
  if (o.type === "percent") return value("Reajuste (%)", "Ex.: 5 ou 4,5 (negativo reduz)");
  if (o.type === "amount") return value("Somar ao salário (R$)", "Ex.: 150,00 (negativo subtrai)");
  if (o.code === 26)
    return (
      <Field label="Data do desligamento">
        <input type="date" value={v.end ?? ""} onChange={(e) => m("end", e.target.value)} />
      </Field>
    );
  return (
    <>
      <Field label="Tipo">
        <select value={v.type ?? ""} onChange={(e) => m("type", e.target.value)}>
          {supportData.situations.map((s) => (
            <option key={s}>{s}</option>
          ))}
        </select>
      </Field>
      <div className="sa-linha">
        <Field label="Início">
          <input type="date" value={v.start ?? ""} onChange={(e) => m("start", e.target.value)} />
        </Field>
        <Field label="Fim (retorno previsto)">
          <input type="date" value={v.end ?? ""} onChange={(e) => m("end", e.target.value)} />
        </Field>
      </div>
      <Field label="Justificativa (opcional)">
        <select value={v.justification ?? ""} onChange={(e) => m("justification", e.target.value)}>
          <option value="">—</option>
          {optionsOf(supportData.justifications)}
        </select>
      </Field>
      <small className="muted" style={{ color: "var(--text-muted-fg)" }}>
        Quem já tiver férias/afastamento nessas datas, ou admissão depois delas, fica de fora e
        aparece no resultado com o motivo.
      </small>
    </>
  );
}
