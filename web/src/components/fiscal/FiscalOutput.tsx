import { formatDateBr } from "../../utils/format";
import type { Certificate, Result } from "../../utils/fiscal/files";

/** resultado da geração (arquivo, avisos e prévia) ou a orientação inicial com o certificado */
export function FiscalOutput({
  output,
  j,
  rows,
  aej,
  cert,
}: {
  output: { ok?: Result; resumo?: string; erro?: string } | null;
  j: Result | undefined;
  rows: string[];
  aej: boolean;
  cert: Certificate | null;
}) {
  return (
    <div className="rel-saida">
      {output?.erro ? (
        <div className="aviso">
          <i className="ti ti-alert-circle" />
          <span>{output.erro}</span>
        </div>
      ) : output?.resumo ? (
        <div className="vazio">
          <i className="ti ti-loader-2" /> {output.resumo}
        </div>
      ) : j ? (
        <>
          <div className="aviso info">
            <i className="ti ti-circle-check" />
            <span>
              Arquivo <b>{j.fileName}</b> gerado
              {j.signature ? (
                <>
                  {" "}
                  e <b>assinado</b> ({j.signatureFileName})
                </>
              ) : null}{" "}
              (
              {aej
                ? `${j.records} linhas`
                : j.punches != null
                  ? `${j.records} registros, ${j.punches} marcações${j.firstNsr ? `, NSR ${j.firstNsr} a ${j.lastNsr}` : ""}`
                  : `${j.records} marcações`}
              ) e baixado.
            </span>
          </div>
          {(j.warnings ?? []).map((a, i) => (
            <div key={i} className="aviso">
              <i className="ti ti-alert-triangle" />
              <span>{a}</span>
            </div>
          ))}
          <pre className="fis-previa">
            {rows.slice(0, 40).join("\n")}
            {rows.length > 40 ? "\n…" : ""}
          </pre>
        </>
      ) : (
        <div className="vazio">
          Escolha a empresa{aej ? ", o período" : ""} e clique em <b>Gerar e baixar</b>.<br />
          <small>
            Confira o arquivo no Validador de Arquivos do MTE. O arquivo sai junto com a assinatura
            digital (.p7s, CAdES) feita com o certificado ICP-Brasil configurado no servidor.
          </small>
          <div style={{ marginTop: 8 }}>
            {cert ? (
              cert.configured ? (
                <small
                  style={{ color: cert.expired ? "var(--red,#dc2626)" : "var(--green,#16a34a)" }}
                >
                  <i className="ti ti-certificate" /> Certificado: {cert.holder} —{" "}
                  {cert.expired ? "VENCIDO em" : "válido até"} {formatDateBr(cert.validUntil)}
                </small>
              ) : (
                <small style={{ color: "var(--red-fg,#dc2626)" }}>
                  <i className="ti ti-alert-triangle" /> Sem certificado ICP-Brasil configurado: os
                  arquivos saem sem a assinatura exigida pela Portaria 671.
                </small>
              )
            ) : null}
          </div>
        </div>
      )}
    </div>
  );
}
