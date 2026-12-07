/* Cadastro de pessoa › bloco 2 (Trabalho): vínculo, empresa/departamento/cargo e marcações de gestor */
import { Field } from "../common/Field";
import type { PersonState } from "./usePerson";
import type { PersonFormParts } from "./PersonFormParts";
import { PeopleManager, PpeManager } from "./PersonManagers";

export function PersonBlockWork({ p, f }: { p: PersonState; f: PersonFormParts }) {
  const { pk, txt, change } = p;
  const { entry, table } = f;
  return (
    <>
      <section className="fs" style={{ order: 0 }}>
        <h4>
          <i className="ti ti-id" /> Vínculo
        </h4>
        <div className="fgrid">
          {entry("admissionDate", "Admissão", { type: "date" }, true)}
          {entry("salary", "Salário (R$)", {
            type: "number",
            step: "0.01",
            min: 0,
            inputMode: "decimal",
            placeholder: "0,00",
          })}
          <Field label="Tipo de colaborador">
            <select
              name="category"
              value={txt("category")}
              onChange={(e) => change("category", e.target.value)}
            >
              <option value="0">Mensalista</option>
              <option value="1">Horista</option>
              <option value="2">Estagiário</option>
              <option value="3">Professor</option>
            </select>
          </Field>
          {table("companyCode", "companies", "Empresa", true)}
          {table("departmentCode", "departments", "Departamento", true)}
          {table("costCenterCode", "costCenters", "Centro de custo", true)}
          {table("jobTitleCode", "jobTitles", "Cargo", true)}
        </div>
      </section>
      {pk ? (
        <PpeManager pk={pk} />
      ) : (
        <div className="epi-gestor-ck">
          <small className="muted">
            <i className="ti ti-helmet" /> Gestor de materiais (EPI): salve o cadastro para marcar.
          </small>
        </div>
      )}
      {pk ? (
        <PeopleManager pk={pk} />
      ) : (
        <div className="epi-gestor-ck">
          <small className="muted">
            <i className="ti ti-users" /> Gestor de pessoas: salve o cadastro para marcar.
          </small>
        </div>
      )}
    </>
  );
}
