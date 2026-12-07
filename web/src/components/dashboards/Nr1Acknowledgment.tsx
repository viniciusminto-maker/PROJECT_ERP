/* ciência do responsável: nome completo, CPF e aceite do termo (fica gravado, sem poder alterar) */
import { useEffect, useState } from "react";
import { nr1Service } from "../../service/nr1";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { errorText } from "../../utils/format";
import { isValidCpf, digitsOnly } from "../../utils/persons/rules";
import type { Nr1Term, Signature } from "../../model/nr1";

export function Acknowledgment({
  enable,
  target,
  onCancel,
  onSign,
}: {
  enable: boolean;
  target: string;
  onCancel: () => void;
  onSign: (a: Signature) => Promise<void>;
}) {
  const [term, setTerm] = useState<Nr1Term | null>(enable ? null : {});
  const [termError, setTermError] = useState("");
  const [v, setV] = useState<Signature>({
    legalBasis: "",
    responsibleName: "",
    responsibleCpf: "",
    termAccepted: false,
  });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (enable)
      nr1Service
        .term()
        .then(setTerm)
        .catch((e: unknown) => setTermError(errorText(e)));
  }, [enable]);
  const mask = (s: string) =>
    digitsOnly(s)
      .slice(0, 11)
      .replace(/(\d{3})(\d)/, "$1.$2")
      .replace(/(\d{3})(\d)/, "$1.$2")
      .replace(/(\d{3})(\d{1,2})$/, "$1-$2");
  async function ok() {
    const cpf = digitsOnly(v.responsibleCpf);
    const e =
      enable && v.legalBasis.trim().length < 10
        ? "Informe a base legal e a avaliação de impacto (mínimo 10 caracteres)."
        : !/\S+\s+\S+/.test(v.responsibleName.trim())
          ? "Informe o nome completo do responsável."
          : !isValidCpf(cpf)
            ? "CPF inválido."
            : enable && !v.termAccepted
              ? "É preciso aceitar o termo para ligar."
              : "";
    setError(e);
    if (e) return;
    setBusy(true);
    await onSign({
      responsibleName: v.responsibleName.trim(),
      responsibleCpf: cpf,
      legalBasis: enable ? v.legalBasis.trim() : "",
      termAccepted: enable && v.termAccepted,
    });
    setBusy(false);
  }
  return (
    <Modal
      title={`${enable ? "Ligar" : "Desligar"} o NR-1 em ${target}`}
      isOpen
      onClose={onCancel}
      width={620}
      footer={
        <>
          <button className="btn ghost" onClick={onCancel}>
            Cancelar
          </button>
          <button
            className={"btn " + (enable ? "primary" : "perigo")}
            disabled={busy || (enable && !term?.text)}
            onClick={ok}
          >
            {enable ? "Assinar e ligar" : "Assinar e desligar"}
          </button>
        </>
      }
    >
      <div style={{ fontSize: 13.5, lineHeight: 1.5 }}>
        {termError ? (
          <div className="aviso">
            <span>{termError}</span>
          </div>
        ) : null}
        {enable ? (
          <Field label="Base legal e avaliação de impacto aprovada pela DPO *">
            <textarea
              rows={3}
              value={v.legalBasis}
              onChange={(e) => setV({ ...v, legalBasis: e.target.value })}
              placeholder="Ex.: art. 11, II, b da LGPD — AIP nº 01/2026 aprovada pela DPO em ..."
              autoFocus
            />
          </Field>
        ) : (
          <p style={{ margin: "0 0 8px" }}>
            O ponto continua normal; a feição deixa de ser lida e guardada.
          </p>
        )}
        <div className="sa-linha">
          <Field label="Nome completo do responsável *" style={{ flex: 2 }}>
            <input
              maxLength={120}
              autoComplete="off"
              value={v.responsibleName}
              onChange={(e) => setV({ ...v, responsibleName: e.target.value })}
              autoFocus={!enable}
            />
          </Field>
          <Field label="CPF do responsável *">
            <input
              maxLength={14}
              inputMode="numeric"
              placeholder="000.000.000-00"
              autoComplete="off"
              value={v.responsibleCpf}
              onChange={(e) => setV({ ...v, responsibleCpf: mask(e.target.value) })}
            />
          </Field>
        </div>
        {enable ? (
          <>
            <div className="aviso info" style={{ margin: "6px 0" }}>
              <span style={{ fontSize: 12.5, whiteSpace: "pre-wrap" }}>
                <b>Termo de ciência ({term?.version ?? "…"})</b>
                <br />
                {term?.text ?? "Carregando o termo…"}
              </span>
            </div>
            <label className="ck">
              <input
                type="checkbox"
                checked={v.termAccepted}
                disabled={!term?.text}
                onChange={(e) => setV({ ...v, termAccepted: e.target.checked })}
              />{" "}
              Li e aceito o termo. Meu nome, CPF, data, hora e endereço de acesso ficam registrados
              como assinatura.
            </label>
          </>
        ) : null}
        {error ? (
          <div role="alert" style={{ color: "var(--red-fg,#dc2626)", fontSize: 12.5, marginTop: 6 }}>
            {error}
          </div>
        ) : null}
      </div>
    </Modal>
  );
}
