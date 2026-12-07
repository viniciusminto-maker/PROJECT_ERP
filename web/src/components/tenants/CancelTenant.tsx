import { tenantsService } from "../../service/tenants";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { errorText } from "../../utils/format";
import { cancelError, todayLocal } from "../../utils/tenants/format";
import { useToast } from "../common/Toast";
import { useState } from "react";
import type { Base } from "./types";

export function CancelTenant({ b, onClose }: { b: Base; onClose: (ok: boolean) => void }) {
  const toast = useToast();
  const [v, setV] = useState({ data: todayLocal(), motivo: "", ciente: false });
  const [error, setError] = useState("");
  async function ok() {
    const e = cancelError(v);
    setError(e);
    if (e) return;
    try {
      const j = await tenantsService.cancel(b.id, {
        date: v.data,
        reason: v.motivo.trim(),
        acknowledged: true,
      });

      toast(j.message || "Cancelamento registrado.", "ok");
      onClose(true);
    } catch (x) {
      setError(errorText(x));
    }
  }
  return (
    <Modal
      title={
        <>
          <i className="ti ti-trash" /> Cancelar {b.label}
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
          <button className="btn perigo" onClick={ok}>
            <i className="ti ti-plug-off" /> Tirar do ar
          </button>
        </>
      }
    >
      <div style={{ fontSize: 13.5, lineHeight: 1.5 }}>
        <p style={{ margin: "0 0 10px" }}>
          Na data do cancelamento a base <b>sai do ar</b>: usuários, aparelhos e sessões são
          desligados. Para voltar, use <b>Ativar</b> na lixeira, com o motivo e a documentação.
        </p>
        <Field label="Data do cancelamento *">
          <input
            type="date"
            value={v.data}
            onChange={(e) => setV({ ...v, data: e.target.value })}
          />
        </Field>
        <Field label="Motivo *">
          <textarea
            rows={3}
            maxLength={1000}
            value={v.motivo}
            autoFocus
            placeholder="Ex.: rescisão do contrato a pedido do cliente (e-mail de 20/10/2026)"
            onChange={(e) => setV({ ...v, motivo: e.target.value })}
          />
        </Field>
        <label className="ck" style={{ alignItems: "flex-start", marginTop: 6 }}>
          <input
            type="checkbox"
            checked={v.ciente}
            onChange={(e) => setV({ ...v, ciente: e.target.checked })}
          />{" "}
          <span>
            <b>Termo:</b> este botão só tira a base do ar. <b>Nenhum dado é apagado</b> por ele nem
            por rotina automática. Guardar os dados em zip e descartar dado sensível (rosto, NR-1,
            GPS) são feitos <b>à mão</b> pelo responsável, no servidor, e ficam registrados.
          </span>
        </label>
        {error ? <div style={{ color: "var(--red-fg,#dc2626)", fontSize: 12.5 }}>{error}</div> : null}
      </div>
    </Modal>
  );
}
