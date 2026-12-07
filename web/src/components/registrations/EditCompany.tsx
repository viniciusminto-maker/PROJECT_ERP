import { useState, type ReactNode } from "react";
import { Field } from "../common/Field";
import { isValidCnpj, isValidCpfDoc, maskDocument } from "../../utils/registrations/rules";
import { maskCaepf, maskCno, type CompanyListItem } from "../../utils/registrations/companies";
import { RegistrationNotice, EditorHeader, QuestionDialog, Req, Section } from "./shared";
import { useCompanyEditor } from "./useCompanyEditor";
import { deleteRegistration } from "../../service/registrations";

export function EditCompany({
  id,
  list,
  onClose,
  onSaved,
}: {
  id: number | null;
  list: CompanyListItem[];
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    e,
    logo,
    setLogo,
    question,
    setQuestion,
    saving,
    s,
    change,
    postalCode,
    readLogo,
    save,
  } = useCompanyEditor(id, list, onSaved);
  if (!e) return <div className="empty-state">Carregando…</div>;
  const doc = maskDocument(s("documentType"), s("document"));
  const full =
    (s("documentType") === "CNPJ" && doc.puro.length === 14) ||
    (s("documentType") === "CPF" && doc.puro.length === 11);
  const docOk = !doc.puro
    ? ""
    : !full
      ? "Incompleto"
      : (s("documentType") === "CNPJ" ? isValidCnpj(doc.puro) : isValidCpfDoc(doc.puro))
        ? "ok"
        : "erro";
  const t = (
    k: string,
    caption: ReactNode,
    cls: string,
    props: React.InputHTMLAttributes<HTMLInputElement> = {},
  ) => (
    <Field label={caption} className={cls}>
      <input
        data-campo={k}
        className={errors.tem(k) ? "erro" : undefined}
        value={s(k)}
        onChange={(ev) => change(k, ev.target.value)}
        {...props}
      />
    </Field>
  );
  return (
    <>
      <EditorHeader
        title={id ? `Edição de empresa – ${s("legalName")}` : "Nova empresa"}
        dirty={dirty}
        saving={saving}
        onBack={() => canLeave() && onClose()}
        onSave={save}
        onDelete={
          id
            ? () =>
                setQuestion({
                  title: "Excluir empresa",
                  text: `Deseja excluir a empresa "${s("legalName")}"?\nEla deixará de aparecer nas listas.`,
                  ok: "Excluir",
                  danger: true,
                  action: () =>
                    deleteRegistration("companies", id)
                      .then((r) => {
                        toast(r.message ?? "Excluída.");
                        setDirty(false);
                        onClose();
                      })
                      .catch(errors.mostrar),
                })
            : undefined
        }
      />
      <Section icon="ti-building" title="Dados principais">
        <div className="cad-grid">
          <div className="c8">
            <div className="cad-grid">
              {t("code", <Req t="Código" />, "c3", { type: "number", min: 1 })}
              {t("legalName", <Req t="Razão social" />, "c9", { maxLength: 200 })}
              {t("tradeName", "Nome fantasia", "c6", { maxLength: 200 })}
              <Field label={<Req t="Tipo de documento" />} className="c6">
                <select
                  data-campo="documentType"
                  value={s("documentType")}
                  onChange={(ev) => {
                    change("documentType", ev.target.value);
                    change("document", maskDocument(ev.target.value, s("document")).texto);
                  }}
                >
                  <option>CNPJ</option>
                  <option>CPF</option>
                </select>
              </Field>
              <div className={"f c6" + (errors.tem("document") ? " erro" : "")}>
                <label htmlFor="emp-doc">
                  <Req t="Documento" />
                </label>
                <input
                  id="emp-doc"
                  data-campo="document"
                  value={s("document")}
                  placeholder="00.000.000/0000-00"
                  style={{ textTransform: "uppercase" }}
                  onChange={(ev) =>
                    change("document", maskDocument(s("documentType"), ev.target.value).texto)
                  }
                />
                <div className="ajuda">
                  {docOk === "ok" ? (
                    <span style={{ color: "var(--green-fg)" }}>✔ válido</span>
                  ) : docOk === "erro" ? (
                    <span style={{ color: "var(--red-fg)" }}>✖ número inválido</span>
                  ) : (
                    docOk
                  )}
                </div>
              </div>
              <Field
                label={
                  <>
                    CAEPF <small className="muted">(opcional)</small>
                  </>
                }
                className="c6"
              >
                <input
                  data-campo="caepf"
                  className={errors.tem("caepf") ? "erro" : undefined}
                  maxLength={18}
                  value={s("caepf")}
                  placeholder="000.000.000/000-00"
                  onChange={(ev) => change("caepf", maskCaepf(ev.target.value))}
                />
              </Field>
              <Field
                label={
                  <>
                    CNO <small className="muted">(opcional, obra)</small>
                  </>
                }
                className="c6"
              >
                <input
                  data-campo="cno"
                  className={errors.tem("cno") ? "erro" : undefined}
                  maxLength={15}
                  value={s("cno")}
                  placeholder="00.000.00000/00"
                  onChange={(ev) => change("cno", maskCno(ev.target.value))}
                />
              </Field>
              {s("cei")
                ? t("cei", "CEI (antigo)", "c6", {
                    maxLength: 30,
                    title:
                      "O CEI foi substituído pelo CAEPF/CNO; fica só para consulta e para o AFD quando não houver CAEPF nem CNO",
                  })
                : null}
              {t("stateRegistration", "Inscrição estadual", "c6", { maxLength: 30 })}
              {t("phone", "Telefone", "c6", { maxLength: 15 })}
            </div>
          </div>
          <LogoDrop logo={logo} setLogo={setLogo} readLogo={readLogo} setDirty={setDirty} />
        </div>
      </Section>
      <Section
        icon="ti-map-pin"
        title="Endereço"
        dir="digite o CEP que o endereço é preenchido sozinho"
      >
        <div className="cad-grid">
          <Field label="CEP" className="c3">
            <input
              data-campo="zipCode"
              className={errors.tem("zipCode") ? "erro" : undefined}
              value={s("zipCode")}
              placeholder="00000-000"
              maxLength={9}
              onChange={(ev) => void postalCode(ev.target.value)}
            />
          </Field>
          {t("address", "Endereço", "c7", { maxLength: 180 })}
          {t("number", "Número", "c2", { maxLength: 15 })}
          {t("complement", "Complemento", "c4", {
            maxLength: 100,
            placeholder: "Apto, bloco, sala…",
          })}
          {t("district", "Bairro", "c4", { maxLength: 200 })}
          {t("city", "Cidade", "c3")}
          {t("state", "UF", "c1", { maxLength: 2, style: { textTransform: "uppercase" } })}
        </div>
      </Section>
      <Section icon="ti-calendar" title="Período de apuração atual">
        <RegistrationNotice info>
          Esse é o período usado por padrão nos relatórios (espelho, fechamento, banco de horas) e
          nos arquivos AFD/AEJ quando você escolhe "período da empresa".
        </RegistrationNotice>
        <div className="cad-grid">
          {t("periodStart", "Início", "c3", { type: "date" })}
          {t("periodEnd", "Fim", "c3", { type: "date" })}
        </div>
      </Section>
      <Section icon="ti-message" title="Dados adicionais">
        <Field label="Mensagem do recibo de banco de horas">
          <textarea
            data-campo="hourBankReceiptMessage"
            maxLength={300}
            value={s("hourBankReceiptMessage")}
            onChange={(ev) => change("hourBankReceiptMessage", ev.target.value)}
          />
        </Field>
      </Section>
      {errors.janela}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}

/** logo da empresa: arrastar e soltar, clicar para escolher ou remover */
function LogoDrop({
  logo,
  setLogo,
  readLogo,
  setDirty,
}: {
  logo: { url: string | null; changed: boolean; base64?: string | null };
  setLogo: (l: { url: string | null; changed: boolean; base64?: string | null }) => void;
  readLogo: (f: File | undefined) => void;
  setDirty: (v: boolean) => void;
}) {
  const [dragOver, setDragOver] = useState(false);
  return (
    <div className="c4">
      <div className="f">
        <label htmlFor="emp-logo">Logo da empresa</label>
        <div
          className={"logo-drop" + (dragOver ? " sobre" : "")}
          role="button"
          tabIndex={0}
          onClick={() => document.getElementById("emp-logo")?.click()}
          onKeyDown={(ev) => {
            if (ev.key === "Enter" || ev.key === " ") document.getElementById("emp-logo")?.click();
          }}
          onDragOver={(ev) => {
            ev.preventDefault();
            setDragOver(true);
          }}
          onDragLeave={() => setDragOver(false)}
          onDrop={(ev) => {
            ev.preventDefault();
            setDragOver(false);
            readLogo(ev.dataTransfer.files[0]);
          }}
        >
          {logo.url ? (
            <>
              <img src={logo.url} alt="Logo da empresa" />
              <button
                type="button"
                className="rm"
                title="Remover logo"
                onClick={(ev) => {
                  ev.stopPropagation();
                  setLogo({ url: null, changed: true, base64: null });
                  setDirty(true);
                }}
              >
                <i className="ti ti-x" />
              </button>
            </>
          ) : logo.changed ? (
            <>
              <i className="ti ti-photo" style={{ fontSize: 34 }} />
              Logo removido. Clique para escolher outro.
            </>
          ) : (
            <>
              <i className="ti ti-photo" style={{ fontSize: 34 }} />
              Arraste e solte o logo aqui
              <br />
              ou <b>clique para selecionar</b>
              <small>JPG ou PNG • máximo 5 MB</small>
            </>
          )}
        </div>
        <input
          id="emp-logo"
          type="file"
          accept="image/png,image/jpeg"
          hidden
          onChange={(ev) => {
            readLogo(ev.target.files?.[0]);
            ev.target.value = "";
          }}
        />
      </div>
    </div>
  );
}
