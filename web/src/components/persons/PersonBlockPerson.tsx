/* Cadastro de pessoa › bloco 1 (Pessoa): foto e dados pessoais (CPF, duplo vínculo, PIS, crachá, folha) */
import { Field } from "../common/Field";
import { otherCpfPending, otherCpfPlaces } from "../../utils/persons/person";
import type { PersonState } from "./usePerson";
import type { PersonFormParts } from "./PersonFormParts";

function PersonPhotoSection({ p }: { p: PersonState }) {
  const { photoImg, photo, file, setCamera, currentPhoto, setPhoto, pk, chooseFile } = p;
  return (
    <section className="fs" data-px="foto" style={{ order: 0 }}>
      <h4>
        <i className="ti ti-camera" /> Foto
      </h4>
      <div style={{ display: "flex", gap: 16, alignItems: "center", flexWrap: "wrap" }}>
        <div
          data-px-foto=""
          style={{
            width: 110,
            height: 110,
            borderRadius: 14,
            background: "var(--panel-2-bg)",
            display: "flex",
            alignItems: "center",
            justifyContent: "center",
            overflow: "hidden",
            fontSize: 40,
            color: "var(--text-dim-fg)",
          }}
        >
          {photoImg ? (
            <img
              src={photoImg}
              alt="Foto do colaborador"
              style={{ width: "100%", height: "100%", objectFit: "cover" }}
            />
          ) : (
            <i className={"ti " + (photo ? "ti-user-off" : "ti-user")} />
          )}
        </div>
        <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
          <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
            <button type="button" className="btn ghost" onClick={() => file.current?.click()}>
              <i className="ti ti-upload" /> Escolher arquivo
            </button>
            <button type="button" className="btn ghost" onClick={() => setCamera(true)}>
              <i className="ti ti-camera" /> Tirar foto
            </button>
            {currentPhoto || (photo && "dataUrl" in photo) ? (
              <button
                type="button"
                className="btn ghost"
                onClick={() => setPhoto(pk ? { remover: true } : null)}
              >
                <i className="ti ti-trash" /> Remover
              </button>
            ) : null}
          </div>
          <small style={{ color: "var(--text-muted-fg)" }}>
            {photo && "remover" in photo
              ? "A foto será removida ao salvar."
              : photo
                ? "Nova foto: será gravada ao clicar em Salvar."
                : "JPG ou PNG. A foto também é usada no reconhecimento facial do ponto."}
          </small>
          <input
            ref={file}
            type="file"
            accept="image/jpeg,image/png"
            hidden
            onChange={(e) => {
              void chooseFile(e.target.files?.[0]);
              e.target.value = "";
            }}
          />
        </div>
      </div>
    </section>
  );
}

/** CPF já cadastrado em outro cadastro ativo: sugere marcar o duplo vínculo */
function PersonCpfWarning({ p }: { p: PersonState }) {
  const { otherCpfs, markDouble } = p;
  if (!otherCpfs) return null;
  return (
    <div className="dv-aviso">
      <i className="ti ti-alert-triangle" />
      {/* prettier-ignore */}
      <div>
        <b>Este CPF já está cadastrado</b> em{" "}
        {otherCpfPlaces(otherCpfs.others)}
        . Se é a mesma pessoa em outro vínculo, marque <b>Duplo vínculo</b>
        {otherCpfs.suggestedLinkNumber ? (
          <>
            {" "}
            com o nº <b>{otherCpfs.suggestedLinkNumber}</b>
          </>
        ) : null}{" "}
        neste cadastro.
        {otherCpfPending(otherCpfs.withoutNumber)}{" "}
        <button
          type="button"
          className="btn ghost"
          onClick={() => markDouble(otherCpfs.suggestedLinkNumber)}
        >
          Marcar duplo vínculo
          {otherCpfs.suggestedLinkNumber ? " nº " + otherCpfs.suggestedLinkNumber : ""}
        </button>
      </div>
    </div>
  );
}

function PersonPersonalData({ p, parts }: { p: PersonState; parts: PersonFormParts }) {
  const { pk, txt, change, checkCpf, record, setRecord, dv } = p;
  const { entry, caption } = parts;
  return (
    <section className="fs" style={{ order: 1 }}>
      <h4>
        <i className="ti ti-user" /> Dados Pessoais
      </h4>
      <div className="fgrid">
        {entry("name", "Nome completo", { maxLength: 100, autoFocus: !pk }, true, true)}
        <Field label={caption("Sexo", true)} className="obrig">
          <select
            name="sex"
            required
            value={txt("sex")}
            onChange={(e) => change("sex", e.target.value)}
          >
            <option value="M">Masculino</option>
            <option value="F">Feminino</option>
          </select>
        </Field>
        {entry("cpf", "CPF", {
          maxLength: 14,
          placeholder: "000.000.000-00",
          onBlur: () => void checkCpf(),
        })}
        <div className={"f dv-box" + (record.dualLink ? " ativo" : "")}>
          <label title="Mesma pessoa com mais de um cadastro (empresas/folhas diferentes). O CPF passa a ter 12 dígitos: nº do vínculo na frente + CPF.">
            Duplo vínculo
          </label>
          <div className="f-row dv-row">
            <label className="dv-chk">
              <input
                type="checkbox"
                name="dualLink"
                checked={!!record.dualLink}
                onChange={(e) =>
                  setRecord((f) => ({
                    ...f,
                    dualLink: e.target.checked,
                    linkNumber: e.target.checked ? String(f.linkNumber || "1") : "",
                  }))
                }
              />{" "}
              Sim
            </label>
            <select
              name="linkNumber"
              title="Número do vínculo (12º dígito do CPF)"
              value={txt("linkNumber")}
              disabled={!record.dualLink}
              required={!!record.dualLink}
              onChange={(e) => change("linkNumber", e.target.value)}
              aria-label="Número do vínculo"
            >
              <option value="">Nº</option>
              {[1, 2, 3, 4, 5, 6, 7, 8, 9].map((n) => (
                <option key={n}>{n}</option>
              ))}
            </select>
          </div>
          <small className={"dv-cpf12" + (dv.error ? " erro" : "")}>{dv.text}</small>
        </div>
        <PersonCpfWarning p={p} />
        {entry("pis", "PIS")}
        {entry("badge", "Crachá", {}, true)}
        {entry("payrollCode", "Folha", { type: "number" }, true)}
        {entry("birthDate", "Nascimento", { type: "date" })}
      </div>
    </section>
  );
}

export function PersonBlockPerson({ p, f }: { p: PersonState; f: PersonFormParts }) {
  return (
    <>
      <PersonPhotoSection p={p} />
      <PersonPersonalData p={p} parts={f} />
    </>
  );
}
