import { useEffect, useState } from "react";
import { Link } from "react-router";
import { nr1Service } from "../../service/nr1";
import { errorText } from "../../utils/format";
import type { Nr1Companies } from "../../model/nr1";

export function SummaryKey() {
  const [C, setC] = useState<Nr1Companies | null>(null);
  const [error, setError] = useState("");
  useEffect(() => {
    nr1Service
      .companies()
      .then((c) => setC({ ...c, items: c.items ?? [] }))
      .catch((e: unknown) => setError(errorText(e)));
  }, []);
  if (error)
    return (
      <div className="aviso">
        <i className="ti ti-alert-circle" />
        <span>{error}</span>
      </div>
    );
  if (!C) return null;
  const enabledKeys = C.items.filter((e) => e.active),
    disabledKeys = C.items.filter((e) => !e.active);
  return (
    <>
      <div
        className={"aviso " + (enabledKeys.length ? "info" : "warn")}
        style={{ marginBottom: 14 }}
      >
        <i className="ti ti-shield-lock" />
        <span>
          {enabledKeys.length ? (
            <>
              <b>NR-1 ligado em: {enabledKeys.map((e) => e.name).join(", ")}.</b> Só os
              colaboradores dessas empresas aparecem aqui.
              {disabledKeys.length
                ? ` Nas demais (${disabledKeys.map((e) => e.name).join(", ")}) o ponto é normal, sem leitura da feição.`
                : ""}
            </>
          ) : (
            <>
              <b>NR-1 desligado em todas as empresas desta base.</b> O ponto é normal, sem leitura
              da feição. Para ligar é preciso a base legal e a avaliação de impacto aprovadas.
            </>
          )}
          {C.canChange ? (
            <>
              {" "}
              <Link to="/nr1/keys" className="btn btn-sm" style={{ marginLeft: 6 }}>
                <i className="ti ti-settings" /> Ligar / desligar em Configurações
              </Link>
            </>
          ) : null}
        </span>
      </div>
      <div className="aviso warn" style={{ marginBottom: 14 }}>
        <i className="ti ti-lock" />
        <span>
          <b>Dado pessoal sensível · uso restrito</b> (LGPD art. 11): o índice emocional só é
          mostrado ao usuário master e cada consulta fica registrada. Não é diagnóstico.
        </span>
      </div>
    </>
  );
}
