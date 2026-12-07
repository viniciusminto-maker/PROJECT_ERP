import { useState } from "react";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { intOrNull } from "../../utils/registrations/rules";
import { useToast } from "../common/Toast";
import { RegistrationDialog } from "./shared";
import type { Summary } from "./othersTypes";
import { createRegistration } from "../../service/registrations";

export function EditSummary({
  r,
  onClose,
  onSaved,
}: {
  r: Summary;
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const toast = useToast();
  const [c, setC] = useState({
    code: String(r.code),
    description: r.description,
    generatesSummary: !!r.generatesSummary,
    payroll: !!r.payroll,
  });
  async function ok() {
    try {
      const j = await createRegistration("summaries", {
        id: r.id || null,
        ...c,
        code: intOrNull(c.code),
      });
      toast(j.message ?? "Salvo.");
      onSaved(j.id);
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return (
    <RegistrationDialog
      title={`${r.id ? "Editar" : "Novo"} evento de resumo/folha`}
      icon="ti-file-invoice"
      onClose={onClose}
      buttons={
        <>
          <button className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button className="btn primary" onClick={ok}>
            Salvar
          </button>
        </>
      }
    >
      <Field label="Código">
        <input
          type="number"
          value={c.code}
          onChange={(e) => setC({ ...c, code: e.target.value })}
        />
      </Field>
      <Field label="Descrição">
        <input
          maxLength={60}
          value={c.description}
          onChange={(e) => setC({ ...c, description: e.target.value })}
        />
      </Field>
      <label className="ck">
        <input
          type="checkbox"
          checked={c.generatesSummary}
          onChange={(e) => setC({ ...c, generatesSummary: e.target.checked })}
        />{" "}
        Gera resumo (espelho e fechamento)
      </label>
      <label className="ck">
        <input
          type="checkbox"
          checked={c.payroll}
          onChange={(e) => setC({ ...c, payroll: e.target.checked })}
        />{" "}
        Vai para a folha de pagamento
      </label>
    </RegistrationDialog>
  );
}
