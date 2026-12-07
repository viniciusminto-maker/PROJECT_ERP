/* EPI › Estoque: janelas de almoxarifados e de exportação do estoque */
import { useState } from "react";
import { ppeService } from "../../service/ppe";
import { Field } from "../common/Field";
import { errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { onlyActive } from "../../utils/ppe/materials";
import { exportParams, type ExportScope } from "../../utils/ppe/stock";
import type { SupportData } from "../../model/ppe";
import { footer } from "./dialogFooter";

export function Warehouses({
  supportData,
  onClose,
  onDone,
}: {
  supportData: SupportData;
  onClose: () => void;
  onDone: () => void;
}) {
  const toast = useToast();
  const [code, setCode] = useState("");
  const [description, setDescription] = useState("");
  async function ok() {
    if (!code.trim()) return toast("Informe o código.", "erro");
    try {
      const r = await ppeService.saveWarehouse({
        code: code.trim(),
        description: description.trim(),
      });
      toast(r.message ?? "Almoxarifado salvo.");
      onDone();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  return (
    <Modal
      title="Almoxarifados"
      isOpen
      width={560}
      onClose={onClose}
      footer={footer(onClose, "Salvar", () => void ok())}
    >
      {supportData.warehouses.map((a) => (
        <div key={a.code}>
          {a.code} — {a.description}
          {a.active ? "" : " (inativo)"}
        </div>
      ))}
      <br />
      <b>Novo / alterar</b>
      <div className="fgrid">
        <Field label="Código">
          <input value={code} onChange={(e) => setCode(e.target.value)} />
        </Field>
        <Field label="Nome">
          <input value={description} onChange={(e) => setDescription(e.target.value)} />
        </Field>
      </div>
    </Modal>
  );
}

export function ExportOptions({
  supportData,
  screenWarehouse,
  onEnd,
}: {
  supportData: SupportData;
  screenWarehouse: string;
  onEnd: (v: Record<string, string> | null) => void;
}) {
  const [esc, setEsc] = useState<ExportScope>(screenWarehouse ? "warehouse" : "all");
  const [sel, setSel] = useState<Set<string>>(new Set());
  const [error, setError] = useState("");
  return (
    <Modal
      title={
        <>
          <i className="ti ti-file-export" /> Exportar estoque
        </>
      }
      isOpen
      width={520}
      onClose={() => onEnd(null)}
      footer={
        <>
          <button className="btn ghost" onClick={() => onEnd(null)}>
            Cancelar
          </button>
          <button
            className="btn primary"
            onClick={() => {
              if (esc === "selected" && !sel.size)
                return setError("Marque pelo menos um almoxarifado.");
              onEnd(exportParams(esc, screenWarehouse, sel));
            }}
          >
            <i className="ti ti-download" /> Exportar
          </button>
        </>
      }
    >
      <label className="ck">
        <input type="radio" checked={esc === "all"} onChange={() => setEsc("all")} />{" "}
        <span>
          <b>Completo</b> — todos os almoxarifados, com subtotal de cada um
        </span>
      </label>
      <label className="ck">
        <input
          type="radio"
          disabled={!screenWarehouse}
          checked={esc === "warehouse"}
          onChange={() => setEsc("warehouse")}
        />{" "}
        <span>
          <b>Este estoque</b>
          {screenWarehouse
            ? ` — ${screenWarehouse} — ${supportData.warehouses.find((a) => a.code === screenWarehouse)?.description ?? ""}`
            : " (escolha um almoxarifado na tela)"}
        </span>
      </label>
      <label className="ck">
        <input type="radio" checked={esc === "selected"} onChange={() => setEsc("selected")} />{" "}
        <b>Selecionar estoques</b>
      </label>
      {esc === "selected" ? (
        <div
          style={{
            margin: "4px 0 0 26px",
            outline: error ? "2px solid var(--red,#dc2626)" : undefined,
          }}
        >
          {onlyActive(supportData).map((a) => (
            <label key={a.code} className="ck">
              <input
                type="checkbox"
                checked={sel.has(a.code)}
                onChange={(e) =>
                  setSel((s) => {
                    const x = new Set(s);
                    if (e.target.checked) x.add(a.code);
                    else x.delete(a.code);
                    return x;
                  })
                }
              />{" "}
              {a.code} — {a.description}
            </label>
          ))}
        </div>
      ) : null}
      <small className="muted" style={{ display: "block", marginTop: 8 }}>
        Cada linha traz o valor unitário cadastrado do item e o total; os valores são somados por
        almoxarifado e no total geral.
      </small>
      <div style={{ color: "var(--red-fg,#dc2626)", fontSize: 12.5, marginTop: 6 }}>{error}</div>
    </Modal>
  );
}
