/* EPI › Perfis por cargo: edição de um perfil (itens e cargos que usam) */
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import type { JobTitle, Profile } from "../../model/ppe";
import { MaterialPhoto } from "./MaterialPhoto";
import { useEditProfile } from "./useEditProfile";

export function EditProfile({
  p,
  jobTitles,
  onBack,
  onSaved,
}: {
  p: Profile;
  jobTitles: JobTitle[];
  onBack: () => void;
  onSaved: () => void;
}) {
  const editor = useEditProfile(p, onSaved);
  const { code, setCode, description, setDescription, sel, setSel, fc, setFc, save } = editor;
  return (
    <>
      <PageHeader
        title={p.id ? `Perfil ${p.description}` : "Novo perfil de materiais"}
        text="Itens do perfil e os cargos que usam"
      >
        <button className="btn ghost" onClick={onBack}>
          <i className="ti ti-arrow-left" /> Lista
        </button>
        <button className="btn primary" onClick={save}>
          <i className="ti ti-device-floppy" /> Salvar
        </button>
      </PageHeader>
      <div className="panel-card">
        <div className="fgrid">
          <Field label="Código">
            <input value={code} onChange={(e) => setCode(e.target.value)} />
          </Field>
          <Field label="Nome do perfil" style={{ gridColumn: "span 2" }}>
            <input
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Ex.: OPERACIONAL / PRODUÇÃO"
            />
          </Field>
        </div>
      </div>
      <div className="epi-mat-grid">
        <ProfileItems editor={editor} />
        <div className="panel-card">
          <h3>
            <i className="ti ti-briefcase" /> Cargos que usam este perfil
          </h3>
          <input
            value={fc}
            onChange={(e) => setFc(e.target.value)}
            placeholder="Filtrar cargos"
            style={{ width: "100%", marginBottom: 8 }}
          />
          <div className="epi-cargos">
            {jobTitles
              .filter(
                (c) => !fc.trim() || c.description.toLowerCase().includes(fc.trim().toLowerCase()),
              )
              .map((c) => (
                <label key={c.id} className="ck">
                  <input
                    type="checkbox"
                    checked={sel.has(c.id)}
                    onChange={(e) =>
                      setSel((s) => {
                        const x = new Set(s);
                        if (e.target.checked) x.add(c.id);
                        else x.delete(c.id);
                        return x;
                      })
                    }
                  />{" "}
                  {c.description} <small className="muted">({c.activeEmployeeCount})</small>
                </label>
              ))}
          </div>
        </div>
      </div>
    </>
  );
}

/** itens do perfil (quantidade e troca de cada um) e a busca para adicionar */
function ProfileItems({ editor }: { editor: ReturnType<typeof useEditProfile> }) {
  const { mats, rows, setRows, search, setSearch, matches } = editor;
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-helmet" /> Itens
      </h3>
      <div>
        {rows.length ? (
          rows.map((l, i) => {
            const m = mats.find((x) => x.id === l.materialId);
            const set = (x: Partial<typeof l>) =>
              setRows(rows.map((y, k) => (k === i ? { ...y, ...x } : y)));
            return (
              <div key={l.materialId} className="epi-pl">
                <MaterialPhoto m={m ?? { id: l.materialId }} pq />
                <b>{m?.description ?? "?"}</b>
                <label>
                  Qtd{" "}
                  <input
                    type="number"
                    min={1}
                    value={l.quantity}
                    onChange={(e) => set({ quantity: e.target.value })}
                  />
                </label>
                <label>
                  Troca (dias){" "}
                  <input
                    type="number"
                    min={0}
                    value={l.replacementDays}
                    placeholder={m?.replacementDays ? String(m.replacementDays) : ""}
                    onChange={(e) => set({ replacementDays: e.target.value })}
                  />
                </label>
                <button
                  className="btn ghost mini"
                  title="Tirar"
                  onClick={() => setRows(rows.filter((_, k) => k !== i))}
                >
                  <i className="ti ti-trash" />
                </button>
              </div>
            );
          })
        ) : (
          <small className="muted">Nenhum item ainda.</small>
        )}
      </div>
      <div className="epi-add">
        <i className="ti ti-plus" />
        <input
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Adicionar item (nome, código ou CA)"
        />
        {search.trim() ? (
          <div className="epi-sug">
            {matches.length ? (
              matches.map((m) => (
                <button
                  type="button"
                  key={m.id}
                  onClick={() => {
                    if (!rows.some((l) => l.materialId === m.id))
                      setRows([...rows, { materialId: m.id, quantity: "1", replacementDays: "" }]);
                    setSearch("");
                  }}
                >
                  <MaterialPhoto m={m} pq />
                  <span>
                    <b>{m.description}</b>
                    <small>
                      {m.code}
                      {m.caNumber ? " · CA " + m.caNumber : ""}
                    </small>
                  </span>
                </button>
              ))
            ) : (
              <div className="vazio">Nada encontrado.</div>
            )}
          </div>
        ) : null}
      </div>
    </div>
  );
}
