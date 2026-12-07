/* EPI › Materiais: cadastro de um material (com CA da base oficial e a foto) */
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateBr } from "../../utils/format";
import { Modal } from "../common/Modal";
import type { Material, OfficialCa } from "../../model/ppe";
import { Camera } from "./Camera";
import { LargePhoto } from "./MaterialPhoto";
import { readImage } from "./files";
import { useEditMaterial } from "./useEditMaterial";

export function EditMaterial({
  id,
  list,
  onBack,
  onSaved,
}: {
  id: number | null;
  list: Material[];
  onBack: () => void;
  onSaved: (id: number) => void;
}) {
  const editor = useEditMaterial(id, list, onSaved);
  const { m, f, setF, ca, outsideBase, setOutsideBase, camera, setCamera } = editor;
  const { photoVersion, queryCa, save, savePhoto, caExpired } = editor;

  return (
    <>
      <PageHeader
        title={id ? `Material ${f.code}` : "Novo material"}
        text="Com CA: digite o número e o resto vem da base oficial. A foto pode vir do ConsultaCA, de um arquivo ou da câmera."
      >
        <button className="btn ghost" onClick={onBack}>
          <i className="ti ti-arrow-left" /> Lista
        </button>
        <button className="btn primary" onClick={() => void save()}>
          <i className="ti ti-device-floppy" /> Salvar
        </button>
      </PageHeader>
      <div className="epi-mat-grid">
        <div className="panel-card">
          <div className="fgrid">
            <Field label="Código *">
              <input value={f.code} onChange={(e) => setF({ ...f, code: e.target.value })} />
            </Field>
            <Field label="Descrição *" style={{ gridColumn: "span 2" }}>
              <input
                value={f.description}
                onChange={(e) => setF({ ...f, description: e.target.value })}
                placeholder="Ex.: BOTINA DE SEGURANÇA"
              />
            </Field>
            <Field label="Tipo">
              <select value={f.type} onChange={(e) => setF({ ...f, type: e.target.value })}>
                {["EPI", "UNIFORME", "FERRAMENTA", "MATERIAL"].map((t) => (
                  <option key={t}>{t}</option>
                ))}
              </select>
            </Field>
            <Field label="CA (se tiver)">
              <input
                value={f.caNumber}
                inputMode="numeric"
                placeholder="Ex.: 34100"
                onChange={(e) => setF({ ...f, caNumber: e.target.value })}
                onBlur={() => void queryCa(f.caNumber)}
              />
            </Field>
            <Field label="Troca a cada (dias)">
              <input
                type="number"
                min={0}
                value={f.replacementDays}
                placeholder="ex.: 180"
                onChange={(e) => setF({ ...f, replacementDays: e.target.value })}
              />
            </Field>
            <Field label="Estoque mínimo">
              <input
                type="number"
                min={0}
                value={f.minimumStock}
                onChange={(e) => setF({ ...f, minimumStock: e.target.value })}
              />
            </Field>
            <Field label="Valor unitário (R$)">
              <input
                type="number"
                min={0}
                step="0.01"
                value={f.unitPrice}
                onChange={(e) => setF({ ...f, unitPrice: e.target.value })}
              />
            </Field>
            <div className="f" style={{ justifyContent: "flex-end" }}>
              <label className="ck">
                <input
                  type="checkbox"
                  checked={f.controlsStock}
                  onChange={(e) => setF({ ...f, controlsStock: e.target.checked })}
                />{" "}
                Controla estoque
              </label>
            </div>
            <div className="f" style={{ justifyContent: "flex-end" }}>
              <label className="ck">
                <input
                  type="checkbox"
                  checked={f.active}
                  onChange={(e) => setF({ ...f, active: e.target.checked })}
                />{" "}
                Ativo
              </label>
            </div>
          </div>
          <CaInfo ca={ca} caExpired={caExpired} />
        </div>
        <div className="panel-card epi-foto-box">
          <h3>
            <i className="ti ti-photo" /> Foto do item
          </h3>
          <div className="epi-foto-grande">
            <LargePhoto key={photoVersion} id={id} has={m?.hasPhoto} />
          </div>
          {id ? (
            <PhotoSources editor={editor} />
          ) : (
            <small className="muted">Salve o material para anexar a foto.</small>
          )}
        </div>
      </div>
      {camera ? (
        <Camera
          title="Foto do item"
          askItem={false}
          onCancel={() => setCamera(false)}
          onReady={(x) => {
            setCamera(false);
            void savePhoto({ dataUrl: x.photo, camera: true });
          }}
        />
      ) : null}
      <Modal
        title="CA fora da base oficial"
        isOpen={!!outsideBase}
        width={560}
        onClose={() => setOutsideBase(null)}
        footer={
          <>
            <button className="btn ghost" onClick={() => setOutsideBase(null)}>
              Cancelar
            </button>
            <button className="btn primary" onClick={() => void save(true)}>
              Salvar assim
            </button>
          </>
        }
      >
        <p style={{ margin: 0 }}>
          {outsideBase}
          <br />
          <br />
          Salvar mesmo assim, com o CA informado?
        </p>
      </Modal>
    </>
  );
}

/** situação da consulta do CA: consultando, erro ou o cartão com os dados da base oficial */
function CaInfo({
  ca,
  caExpired,
}: {
  ca: { x?: OfficialCa; error?: string; loading?: boolean } | null;
  caExpired: boolean;
}) {
  return (
    <div style={{ marginTop: 12 }}>
      {ca?.loading ? <small className="muted">Consultando a base oficial…</small> : null}
      {ca?.error ? (
        <div className="aviso">
          <i className="ti ti-alert-triangle" />
          <span>{ca.error}</span>
        </div>
      ) : null}
      {ca?.x ? (
        <div className={"epi-ca-card" + (caExpired ? " venc" : "")}>
          <b>
            CA {ca.x.number} — {ca.x.equipment}
          </b>
          <span className={"tag " + (caExpired ? "vermelho" : "verde")}>
            {ca.x.status} · validade {formatDateBr(ca.x.validUntil)}
          </span>
          <small>
            {ca.x.manufacturer}
            {ca.x.reference ? " · ref. " + ca.x.reference : ""}
            {ca.x.color ? " · " + ca.x.color : ""}
          </small>
          {ca.x.approvedFor ? <small className="muted">{ca.x.approvedFor}</small> : null}
        </div>
      ) : null}
    </div>
  );
}

/** de onde vem a foto: arrastar do ConsultaCA, colar o link, enviar arquivo ou tirar com a câmera */
function PhotoSources({ editor }: { editor: ReturnType<typeof useEditMaterial> }) {
  const { url, setUrl, setCamera, dragOver, setDragOver, savePhoto, release, num } = editor;
  return (
    <>
      <div
        className={"epi-drop" + (dragOver ? " sobre" : "")}
        onDragOver={(e) => {
          e.preventDefault();
          setDragOver(true);
        }}
        onDragLeave={() => setDragOver(false)}
        onDrop={(e) => void release(e)}
      >
        <span>
          <b>Com CA:</b> abra o ConsultaCA, <b>arraste a foto</b> do equipamento para cá — ou clique
          com o botão direito na foto, "Copiar endereço da imagem", e cole abaixo.
        </span>
        <div className="epi-drop-l">
          <input
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            placeholder="https://consultaca.com/files/fotos_ca/…"
          />
          <button
            className="btn ghost"
            onClick={() => url.trim() && void savePhoto({ url: url.trim() })}
          >
            Usar link
          </button>
        </div>
        {num ? (
          <a
            className="btn ghost"
            href={"https://consultaca.com/" + num}
            target="_blank"
            rel="noopener noreferrer"
          >
            <i className="ti ti-external-link" /> Abrir no ConsultaCA
          </a>
        ) : null}
      </div>
      <div className="epi-foto-bts">
        <label className="btn ghost">
          <i className="ti ti-upload" /> Enviar arquivo
          <input
            type="file"
            accept="image/*"
            hidden
            onChange={async (e) => {
              const a = e.target.files?.[0];
              e.target.value = "";
              if (a) void savePhoto({ dataUrl: await readImage(a) });
            }}
          />
        </label>
        <button className="btn ghost" onClick={() => setCamera(true)}>
          <i className="ti ti-camera" /> Tirar foto
        </button>
      </div>
    </>
  );
}
