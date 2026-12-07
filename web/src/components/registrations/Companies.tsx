/* Cadastros › Empresas: dados, documento (CNPJ alfanumérico ou CPF), CAEPF/CNO, logo, endereço (CEP), período de apuração */
import { useEffect, useState } from "react";
import { formatDateBr, errorText } from "../../utils/format";
import type { CompanyListItem } from "../../utils/registrations/companies";
import { RegistrationList, WhoUses } from "./shared";
import { EditCompany } from "./EditCompany";
import { listRegistrations } from "../../service/registrations";

export function Companies() {
  const [items, setItems] = useState<CompanyListItem[] | null>(null);
  const [error, setError] = useState("");
  const [edit, setEdit] = useState<number | "novo" | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    listRegistrations<CompanyListItem[]>("companies")
      .then((r) => setItems(Array.isArray(r) ? r : []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (edit !== null)
    return (
      <EditCompany
        id={edit === "novo" ? null : edit}
        list={items ?? []}
        onClose={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
        onSaved={(id) => {
          setEdit(id);
          setN((x) => x + 1);
        }}
      />
    );
  return (
    <RegistrationList
      title="Empresas"
      sub="Dados cadastrais, documentos e período de apuração"
      columns={["Código", "Razão social", "Documento", "Cidade", "Período atual", "Pessoas"]}
      items={items}
      error={error}
      empty={
        <>
          Nenhuma empresa cadastrada. Clique em <b>Novo</b>.
        </>
      }
      onNewItem={() => setEdit("novo")}
      onOpen={(e) => setEdit(e.id)}
      row={(e) => [
        e.code,
        <span key="r">
          <b>{e.legalName}</b>
          <div className="muted">{e.tradeName}</div>
        </span>,
        e.document,
        `${e.city ?? ""}${e.state ? "/" + e.state : ""}`,
        <span key="p" className="muted">
          {e.periodStart ? `${formatDateBr(e.periodStart)} a ${formatDateBr(e.periodEnd)}` : "—"}
        </span>,
        <WhoUses key="q" type="company" id={e.id} n={e.activeEmployeeCount} />,
      ]}
    />
  );
}
