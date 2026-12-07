/* Novo item de tabela (departamento, cargo, ...) */
import { useState } from "react";
import { createLookup } from "../../service/registrations";
import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { Modal } from "../common/Modal";

/* ---------- novo item de tabela (departamento, cargo, ...) ---------- */
export function NewItem({
  type,
  label,
  onCreated,
  onClose,
}: {
  type: string;
  label: string;
  onCreated: (code: string) => void;
  onClose: () => void;
}) {
  const [code, setCode] = useState("");
  const [description, setDescription] = useState("");
  const [error, setError] = useState("");
  async function create() {
    if (!/^\d+$/.test(code)) return setError("Código inválido (só números).");
    if (!description.trim()) return setError("Informe a descrição.");
    try {
      await createLookup(type, { code: Number(code), description: description.trim() });
      onCreated(code);
    } catch (e) {
      setError(errorText(e));
    }
  }
  return (
    <Modal
      title={`Novo(a) ${label}`}
      isOpen
      onClose={onClose}
      width={380}
      footer={
        <>
          <button type="button" className="btn ghost" onClick={onClose}>
            Cancelar
          </button>
          <button type="button" className="btn primary" onClick={create}>
            <i className="ti ti-check" /> Criar
          </button>
        </>
      }
    >
      <Field label="Código" style={{ marginBottom: 12 }}>
        <input type="number" value={code} onChange={(e) => setCode(e.target.value)} autoFocus />
      </Field>
      <Field label="Descrição">
        <input
          value={description}
          maxLength={200}
          onChange={(e) => setDescription(e.target.value)}
          onKeyDown={(e) => e.key === "Enter" && create()}
        />
      </Field>
      <Notice text={error} />
    </Modal>
  );
}
