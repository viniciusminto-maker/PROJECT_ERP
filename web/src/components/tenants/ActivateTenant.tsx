import { useState } from "react";
import { tenantsService } from "../../service/tenants";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { errorText } from "../../utils/format";
import { activateError, REASONS } from "../../utils/tenants/format";
import { useToast } from "../common/Toast";
import type { Cancellation } from "./types";

export function ActivateTenant({
  x,
  onClose,
}: {
  x: Cancellation;
  onClose: (ok: boolean) => void;
}) {
  const toast = useToast();
  const [v, setV] = useState({ motivo: "", documento: "" });
  const [fileObj, setFileObj] = useState<File | null>(null);
  const [error, setError] = useState("");
  async function ok() {
    const e = activateError(v, fileObj);
    setError(e);
    if (e) return;
    try {
      const body: Record<string, unknown> = { reason: v.motivo, document: v.documento.trim() };
      if (fileObj)
        body.attachment = {
          name: fileObj.name,
          type: fileObj.type,
          base64: await new Promise<string>((res, rejected) => {
            const fr = new FileReader();
            fr.onload = () => res(String(fr.result));
            fr.onerror = () => rejected(new Error("Não foi possível ler o anexo."));
            fr.readAsDataURL(fileObj);
          }),
        };
      const j = await tenantsService.activate(x.id, body);

      toast(j.message || "Base ativada.", "ok");
      onClose(true);
    } catch (y) {
      setError(errorText(y));
    }
  }
  return (
    <Modal
      title={
        <>
          <i className="ti ti-player-play" /> Ativar {x.label}
        </>
      }
      width={560}
      isOpen
      onClose={() => onClose(false)}
      footer={
        <>
          <button className="btn ghost" onClick={() => onClose(false)}>
            Voltar
          </button>
          <button className="btn primary" onClick={ok}>
            <i className="ti ti-player-play" /> Ativar
          </button>
        </>
      }
    >
      <div style={{ fontSize: 13.5, lineHeight: 1.5 }}>
        <p style={{ margin: "0 0 10px" }}>
          A base volta ao ar: religa os usuários e aparelhos que o cancelamento desligou. Informe
          por que e qual documento libera. Fica registrado e não pode ser alterado.
        </p>
        <Field label="Motivo *">
          <select value={v.motivo} onChange={(e) => setV({ ...v, motivo: e.target.value })}>
            <option value="">— escolha —</option>
            {Object.entries(REASONS).map(([k, t]) => (
              <option key={k} value={k}>
                {t}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Documentação *">
          <textarea
            rows={3}
            maxLength={2000}
            value={v.documento}
            placeholder="Ex.: aditivo nº 12/2026 assinado em 22/10; comprovante de pagamento da fatura 0921 de 21/10/2026"
            onChange={(e) => setV({ ...v, documento: e.target.value })}
          />
        </Field>
        <Field label="Anexo (PDF, PNG ou JPG, até 8 MB)">
          <input
            type="file"
            accept="application/pdf,image/png,image/jpeg"
            onChange={(e) => setFileObj(e.target.files?.[0] ?? null)}
          />
        </Field>
        {error ? <div style={{ color: "var(--red-fg,#dc2626)", fontSize: 12.5 }}>{error}</div> : null}
      </div>
    </Modal>
  );
}
