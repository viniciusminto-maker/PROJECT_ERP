/* ---------- chave por base e empresa (só o master) ---------- */

import { useCallback, useEffect, useState } from "react";
import { nr1Service } from "../../service/nr1";
import { useSession } from "../../hooks/useSession";
import { PageHeader } from "../common/PageHeader";
import { errorText } from "../../utils/format";
import { useToast } from "../common/Toast";
import { br } from "../../utils/reports/formats";
import { Acknowledgment } from "./Nr1Acknowledgment";
import type { TenantKey, Signature } from "../../model/nr1";
import { n0, hhmm } from "../../utils/dashboards/nr1";

export function Nr1Keys() {
  const { user } = useSession();
  const toast = useToast();
  const [bases, setTenants] = useState<TenantKey[] | null>(null);
  const [error, setError] = useState("");
  const [request, setRequest] = useState<{
    tenantId: string;
    company: string;
    enable: boolean;
    target: string;
  } | null>(null);
  const load = useCallback(() => {
    nr1Service
      .keys()
      .then((c) => setTenants((c ?? []).map((b) => ({ ...b, companies: b.companies ?? [] }))))
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  useEffect(load, [load]);
  async function sign(a: Signature) {
    if (!request) return;
    try {
      const r = await nr1Service.setKey(request.tenantId, request.company, request.enable, a);
      toast(r.message || "Gravado.", "ok");
      setRequest(null);
      load();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }
  const dh = (v?: string | null) => (v ? `${br(v)} ${hhmm(v)}` : "—");
  return (
    <>
      <PageHeader
        title="NR-1 · chave por base e empresa"
        text="O índice NR-1 usa o rosto do ponto para inferir o estado emocional do colaborador (dado sensível de saúde). Ele fica desligado por padrão: empresa desligada faz o ponto normal, sem medir nem guardar nada da feição. Ligue só com a base legal e a avaliação de impacto aprovadas pela DPO (fica registrado quem ligou, quando e por quê)."
      />
      {!user?.master ? (
        <div className="aviso">
          <span>Somente o usuário master liga ou desliga o NR-1.</span>
        </div>
      ) : error ? (
        <div className="aviso">
          <i className="ti ti-alert-circle" />
          <span>{error}</span>
        </div>
      ) : !bases ? (
        <div className="aviso info">
          <span>Carregando as bases…</span>
        </div>
      ) : (
        bases.map((B) => {
          const enabledKeys = B.companies.filter((e) => e.active).length;
          const allOn = B.companies.length > 0 && enabledKeys === B.companies.length;
          return (
            <div key={B.id} className="panel-card">
              <h3>
                <i className="ti ti-database" /> {B.name}{" "}
                {B.current ? <span className="chip verde">em uso</span> : null}
                <small style={{ fontWeight: 400, color: "var(--text-muted-fg)", marginLeft: 6 }}>
                  NR-1 ligado em {enabledKeys} de {B.companies.length} empresa(s)
                </small>
                {B.companies.length ? (
                  <button
                    type="button"
                    className="h3-action"
                    style={{ border: 0, background: "none", padding: 0, fontFamily: "inherit" }}
                    onClick={() =>
                      setRequest({
                        tenantId: B.id,
                        company: "all",
                        enable: !allOn,
                        target: "todas as empresas desta base",
                      })
                    }
                  >
                    {allOn ? "Desligar todas" : "Ligar todas"}
                  </button>
                ) : null}
              </h3>
              {B.error ? (
                <div className="aviso">
                  <span>{B.error}</span>
                </div>
              ) : !B.companies.length ? (
                <div className="aviso info">
                  <span>Nenhuma empresa nesta base.</span>
                </div>
              ) : (
                <div className="rolagem">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Empresa</th>
                        <th>NR-1</th>
                        <th style={{ textAlign: "right" }}>Colaboradores</th>
                        <th style={{ textAlign: "right" }}>Com rosto</th>
                        <th style={{ textAlign: "right" }}>Batidas hoje</th>
                        <th style={{ textAlign: "right" }}>Leituras NR-1</th>
                        <th>Última leitura</th>
                        <th>Base legal / alteração</th>
                        <th />
                      </tr>
                    </thead>
                    <tbody>
                      {B.companies.map((e) => (
                        <tr key={e.id}>
                          <td>
                            <b>{e.name}</b>
                            <br />
                            <small style={{ color: "var(--text-muted-fg)" }}>
                              código {e.code ?? e.id}
                            </small>
                          </td>
                          <td>
                            {e.active ? (
                              <span className="chip verde">Ligado</span>
                            ) : (
                              <span className="chip">Desligado · ponto normal</span>
                            )}
                          </td>
                          <td style={{ textAlign: "right" }}>{n0(e.employees)}</td>
                          <td style={{ textAlign: "right" }}>{n0(e.faces)}</td>
                          <td style={{ textAlign: "right" }}>
                            {n0(e.punchesToday)}
                            {!e.active && (e.punchesToday ?? 0) > 0 ? (
                              <>
                                {" "}
                                <span
                                  className="chip laranja"
                                  title="Batidas hoje sem leitura NR-1: a empresa está desligada"
                                >
                                  sem NR-1
                                </span>
                              </>
                            ) : null}
                          </td>
                          <td style={{ textAlign: "right" }}>{n0(e.readings)}</td>
                          <td>{dh(e.lastReading)}</td>
                          <td style={{ fontSize: 12, color: "var(--text-muted-fg)", maxWidth: 260 }}>
                            {e.legalBasis}
                            {e.responsibleName ? (
                              <>
                                <br />
                                <b>Responsável:</b> {e.responsibleName} · CPF {e.responsibleCpf}
                              </>
                            ) : null}
                            {e.changedBy ? (
                              <>
                                <br />
                                {e.changedBy} · {dh(e.changedAt)}
                              </>
                            ) : null}
                          </td>
                          <td>
                            <button
                              className={"btn btn-sm " + (e.active ? "ghost" : "primary")}
                              onClick={() =>
                                setRequest({
                                  tenantId: B.id,
                                  company: String(e.id),
                                  enable: !e.active,
                                  target: "esta empresa",
                                })
                              }
                            >
                              {e.active ? "Desligar" : "Ligar"}
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          );
        })
      )}
      {request ? (
        <Acknowledgment
          enable={request.enable}
          target={request.target}
          onCancel={() => setRequest(null)}
          onSign={sign}
        />
      ) : null}
    </>
  );
}
