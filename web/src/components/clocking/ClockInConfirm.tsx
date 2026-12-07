import { ConfirmDialog } from "./ConfirmDialog";
import type { Best } from "../../model/clocking";

/** janela de confirmação do ponto: foto, nome, vínculo (duplo vínculo) e Confirmar / Cancelar */
export function ClockInConfirm({
  pendingConfirm,
  setPendingConfirm,
  closeConfirm,
  register,
}: {
  pendingConfirm: { b: Best; foto: string | null; vinc: string };
  setPendingConfirm: (p: { b: Best; foto: string | null; vinc: string }) => void;
  closeConfirm: () => void;
  register: (employeeId: string) => Promise<void>;
}) {
  const vs = pendingConfirm.b.links ?? [];
  return (
    <ConfirmDialog onClose={closeConfirm}>
      <div style={{ padding: "22px 22px 4px" }}>
        <div
          style={{
            width: 120,
            height: 120,
            borderRadius: "50%",
            overflow: "hidden",
            margin: "0 auto 16px",
            border: "2px solid var(--orange-bd)",
            background: "var(--panel-2-bg)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
          }}
        >
          {pendingConfirm.foto ? (
            <img
              src={pendingConfirm.foto}
              alt=""
              style={{ width: "100%", height: "100%", objectFit: "cover" }}
            />
          ) : (
            <div className="ph" style={{ fontSize: 34, fontWeight: 800, color: "var(--text-dim-fg)" }}>
              {pendingConfirm.b.name[0]}
            </div>
          )}
        </div>
        {/* prettier-ignore */}
        <div
          style={{
            textAlign: "center",
            color: "var(--text-muted-fg)",
            fontSize: 12.5,
            fontFamily: "ui-monospace",
          }}
        >
          <strong
            style={{
              color: "var(--text-fg)",
              fontSize: 14.5,
              display: "block",
              marginBottom: 4,
              fontFamily: "inherit",
            }}
          >
            {pendingConfirm.b.name}
          </strong>
          {vs.length === 1 && vs[0]?.company ? vs[0].company + " · " : ""}PK:{" "}
          {pendingConfirm.b.employeeId}
          {vs.length > 1 ? (
            <div className="vinc-box">
              <div className="vinc-tit">Duplo vínculo — registrar em:</div>
              {vs.map((v) => (
                <label
                  key={v.employeeId}
                  className={"vinc-op" + (String(v.employeeId) === pendingConfirm.vinc ? " sel" : "")}
                >
                  <input
                    type="radio"
                    name="vinc"
                    checked={String(v.employeeId) === pendingConfirm.vinc}
                    onChange={() => setPendingConfirm({ ...pendingConfirm, vinc: String(v.employeeId) })}
                  />
                  <span>
                    <b>
                      {v.link ? `Vínculo ${v.link} · ` : ""}
                      {v.company || "Empresa"}
                    </b>
                    <small>
                      Folha {v.payrollCode || v.badge || v.employeeId}
                      {v.jobTitle ? " · " + v.jobTitle : ""}
                    </small>
                  </span>
                </label>
              ))}
            </div>
          ) : null}
        </div>
      </div>
      <div className="box-foot" style={{ justifyContent: "center", gap: 10 }}>
        <button
          className="btn pink"
          style={{ padding: "0 22px", height: 44, fontSize: 14 }}
          onClick={() => void register(pendingConfirm.vinc)}
        >
          ✅ Confirmar
        </button>
        <button
          className="btn ghost"
          style={{ padding: "0 22px", height: 44, fontSize: 14 }}
          onClick={closeConfirm}
        >
          ✖ Cancelar
        </button>
      </div>
    </ConfirmDialog>
  );
}
