/*
 * Registrar ponto pelo site: reconhecimento facial com prova de vivacidade (virar a cabeça para um lado e para o outro),
 * confirmação com escolha do vínculo (duplo vínculo), comprovante do REP-P (Portaria 671) e resumo dos últimos dias.
 * Mesmas rotas do painel atual: POST /api/clocking/recognize, /api/clocking/register, GET /api/clocking/days e /api/app/receipt (contrato novo).
 * Junto com o ponto vão as medidas da feição (NR-1, feicao.ts) — só números; nenhuma foto nova é criada.
 */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { useClockIn } from "./useClockIn";
import { ClockInConfirm } from "./ClockInConfirm";
import { RepReceipt } from "./RepReceipt";
import { Summary } from "./ClockInSummary";
import { TEXT, sealText, sealColorOf } from "../../utils/clocking/clockIn";

export function ClockIn() {
  const {
    video,
    screen,
    phase,
    notice,
    who,
    pendingConfirm,
    setPendingConfirm,
    comp,
    setComp,
    summaryPk,
    error,
    stop,
    enable,
    closeConfirm,
    register,
  } = useClockIn();

  const enabled = phase !== "parada" && phase !== "carregando";
  const seal = sealText(phase);
  const sealColor = sealColorOf(phase);
  return (
    <>
      <PageHeader title="Bater Ponto" text="Reconhecimento facial com prova de vivacidade" />
      <Notice text={error} />
      <div className="ponto-top">
        <div className="result">
          <div className={"alert " + (notice.ok ? "ok" : "warn")}>{notice.text}</div>
          <div className="avatar">
            {who?.foto ? (
              <img src={who.foto} alt="" />
            ) : (
              <div className="ph">{who ? who.b.name[0] : "?"}</div>
            )}
          </div>
          <h3>{who?.b.name ?? "—"}</h3>
          <div className="meta">
            {who ? `PK ${who.b.employeeId} · ${who.conf.toFixed(0)}%` : "—"}
          </div>
        </div>
        <div className="panel-card" style={{ display: "flex", flexDirection: "column", margin: 0 }}>
          <h3>
            <i className="ti ti-camera" /> Câmera
          </h3>
          <div className="cam-box">
            <video
              ref={video}
              autoPlay
              playsInline
              muted
              style={{
                width: "100%",
                height: "100%",
                objectFit: "cover",
                display: enabled ? "block" : "none",
              }}
            />
            <canvas
              ref={screen}
              className="overlay"
              style={{ display: enabled ? "block" : "none" }}
            />
            {seal ? (
              <div
                style={{
                  position: "absolute",
                  top: 12,
                  left: "50%",
                  transform: "translateX(-50%)",
                  zIndex: 5,
                  padding: "9px 14px",
                  borderRadius: 999,
                  fontWeight: 700,
                  fontSize: 13,
                  color: "#d3d8e3",
                  background: sealColor,
                  boxShadow: "0 4px 16px rgba(0,0,0,.5)",
                  maxWidth: "92%",
                  textAlign: "center",
                }}
              >
                {seal}
              </div>
            ) : null}
            {!enabled ? (
              <div className="hint">
                {phase === "carregando" ? (
                  "Carregando o reconhecimento…"
                ) : (
                  <>
                    Câmera parada.
                    <br />
                    Clique em <strong>▶ Ativar</strong>.
                  </>
                )}
              </div>
            ) : null}
          </div>
          <div style={{ display: "flex", gap: 8, marginTop: 12 }}>
            <button
              className="btn primary"
              style={{ flex: 1 }}
              disabled={phase !== "parada"}
              onClick={() => void enable()}
            >
              <i className="ti ti-player-play" /> Ativar
            </button>
            <button className="btn ghost" style={{ flex: 1 }} disabled={!enabled} onClick={stop}>
              <i className="ti ti-player-stop" /> Parar
            </button>
          </div>
          <div className="status-live">
            <span
              className={"dot" + (phase === "identificando" ? " on" : enabled ? " scan" : "")}
            />
            <span>{TEXT[phase]}</span>
          </div>
        </div>
      </div>
      <Summary employeeId={summaryPk} />

      {pendingConfirm ? (
        <ClockInConfirm
          pendingConfirm={pendingConfirm}
          setPendingConfirm={setPendingConfirm}
          closeConfirm={closeConfirm}
          register={register}
        />
      ) : null}
      {comp ? (
        <RepReceipt employeeId={comp.employeeId} c={comp.c} onClose={() => setComp(null)} />
      ) : null}
    </>
  );
}
