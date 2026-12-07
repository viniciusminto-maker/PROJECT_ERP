/*
 * Publicar documento em 3 passos: conteúdo (arquivo PDF/Word/imagem/HTML ou escrever) -> onde a assinatura vai ficar
 * (PDF: desenha o retângulo na página; HTML: no fim ou no marcador {{ASSINATURA}}) -> colaboradores. Mesmas rotas do
 * painel atual: /api/documents/convert, /api/documents/persons e POST /api/documents.
 */
import { Fragment } from "react";
import { PageHeader } from "../common/PageHeader";
import { usePublishDocument } from "./usePublishDocument";
import { StepContent } from "./StepContent";
import { HtmlPosition, PdfPosition } from "./SignaturePosition";
import { StepPersons } from "./StepPersons";
import "../../assets/styles/documents.css";

export function Publish() {
  const {
    navigate,
    step,
    setStep,
    title,
    setTitle,
    description,
    setDescription,
    source,
    setSource,
    file,
    setFile,
    html,
    setHtml,
    pos,
    setPos,
    setChoseHtml,
    persons,
    setPersons,
    sending,
    type,
    htmlContent,
    hasMarker,
    posHtml,
    next,
    publish,
  } = usePublishDocument();
  const steps = ["Conteúdo", "Onde assinar", "Colaboradores"];
  return (
    <>
      <PageHeader
        title="Publicar documento"
        text="O colaborador assina no app, com foto no momento da assinatura"
      >
        <button className="btn ghost" onClick={() => navigate("/documents")}>
          <i className="ti ti-arrow-left" /> Voltar
        </button>
      </PageHeader>
      <div className="doc-passos">
        {steps.map((t, i) => (
          <Fragment key={t}>
            {i ? <i className="lin" /> : null}
            <div className={i === step ? "ativo" : i < step ? "feito" : ""}>
              <span>{i < step ? <i className="ti ti-check" /> : i + 1}</span>
              {t}
            </div>
          </Fragment>
        ))}
      </div>
      <div className="doc-card">
        {step === 0 ? (
          <StepContent
            title={title}
            setTitle={setTitle}
            description={description}
            setDescription={setDescription}
            source={source}
            setSource={setSource}
            file={file}
            onFile={(a) => {
              setFile(a);
              if (!title.trim()) setTitle(a.nome.replace(/\.[^.]+$/, ""));
            }}
            html={html}
            setHtml={setHtml}
          />
        ) : step === 1 ? (
          type === "html" ? (
            <HtmlPosition
              html={htmlContent}
              hasMarker={hasMarker}
              value={posHtml}
              onChange={(v) => {
                setChoseHtml(true);
                setPos({ ...pos, html: v });
              }}
            />
          ) : (
            <PdfPosition base64={file?.conv.pdfBase64 ?? ""} pos={pos} setPos={setPos} />
          )
        ) : (
          <StepPersons sel={persons} setSel={setPersons} />
        )}
      </div>
      <div className="doc-rodape">
        <button className="btn ghost" disabled={!step} onClick={() => setStep(step - 1)}>
          <i className="ti ti-arrow-left" /> Voltar
        </button>
        {step < 2 ? (
          <button className="btn primary" onClick={next}>
            Continuar <i className="ti ti-arrow-right" />
          </button>
        ) : (
          <button className="btn primary" onClick={publish} disabled={sending}>
            {sending ? (
              <>
                <i className="ti ti-loader-2" /> Publicando…
              </>
            ) : (
              <>
                <i className="ti ti-send" /> Publicar para assinar
              </>
            )}
          </button>
        )}
      </div>
    </>
  );
}
