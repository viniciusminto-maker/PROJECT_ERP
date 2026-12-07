/* comprovante do REP-P logo depois da batida (Portaria 671, art. 79/80); some sozinho em 60 s para liberar o terminal */
import { useEffect, useRef } from "react";
import { clockingService } from "../../service/clocking";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import type { Receipt } from "../../model/clocking";

export function RepReceipt({
  employeeId,
  c,
  onClose,
}: {
  employeeId: number;
  c: Receipt;
  onClose: () => void;
}) {
  const toast = useToast();
  const close = useRef(onClose);
  useEffect(() => {
    close.current = onClose;
  });
  useEffect(() => {
    const t = setTimeout(() => close.current(), 60_000);
    const k = (e: KeyboardEvent) => e.key === "Escape" && close.current();
    window.addEventListener("keydown", k);
    return () => {
      clearTimeout(t);
      window.removeEventListener("keydown", k);
    };
  }, []);
  async function pdf() {
    try {
      const d = await clockingService.receipt(employeeId, c.nsr, c.serial);
      const a = document.createElement("a");
      a.href = "data:application/pdf;base64," + d.pdfBase64;
      a.download = d.fileName;
      a.click();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const rowItem = (k: string, v?: string, mono?: boolean) => (
    <div
      style={{
        display: "flex",
        justifyContent: "space-between",
        gap: 12,
        padding: "5px 0",
        borderBottom: "1px solid #eef1f5",
        fontSize: 12.5,
      }}
    >
      <span style={{ color: "#64748b" }}>{k}</span>
      <b
        style={{
          textAlign: "right",
          wordBreak: "break-all",
          ...(mono ? { fontFamily: "ui-monospace,monospace", fontWeight: 500, fontSize: 11 } : {}),
        }}
      >
        {v || "Não informado"}
      </b>
    </div>
  );
  return (
    <div
      id="comp-ov"
      style={{
        position: "fixed",
        inset: 0,
        background: "rgba(15,23,42,.55)",
        zIndex: 9999,
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        padding: 16,
      }}
      onMouseDown={(e) => e.target === e.currentTarget && onClose()}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label={c.title}
        style={{
          background: "#fff",
          borderRadius: 14,
          padding: 22,
          maxWidth: 440,
          width: "100%",
          boxShadow: "0 20px 60px rgba(15,23,42,.35)",
        }}
      >
        <h3 style={{ margin: "0 0 12px", fontSize: 15, color: "#1e293b" }}>{c.title}</h3>
        {rowItem("NSR", c.nsr)}
        {rowItem("Empregador", c.employer.name)}
        {rowItem("CNPJ/CPF", c.employer.doc)}
        {c.employer.cno ? rowItem("CNO/CAEPF", c.employer.cno) : null}
        {rowItem("Local", c.location ?? undefined)}
        {rowItem("Trabalhador", c.worker.name)}
        {rowItem("CPF", c.worker.doc)}
        {rowItem("Data e hora", c.punchTime)}
        {rowItem("Registro INPI", c.inpi ?? undefined)}
        {rowItem("Hash SHA-256", c.hash ?? undefined, true)}
        <div style={{ display: "flex", gap: 10, marginTop: 16, justifyContent: "flex-end" }}>
          <button className="btn ghost" onClick={onClose}>
            Fechar
          </button>
          <button className="btn primary" onClick={() => void pdf()}>
            <i className="ti ti-file-download" /> PDF {c.signed ? "assinado" : ""}
          </button>
        </div>
      </div>
    </div>
  );
}
