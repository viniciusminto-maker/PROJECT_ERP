/* EPI › Materiais (material e CA no mesmo cadastro, foto do ConsultaCA/arquivo/câmera) e Perfis por cargo */
import { useEffect, useState } from "react";
import { ppeService } from "../../service/ppe";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { errorText } from "../../utils/format";
import type { Material } from "../../model/ppe";
import { EditMaterial } from "./EditMaterial";
import { EditProfile } from "./EditProfile";
import { MaterialPhoto, TagCA } from "./MaterialPhoto";
import { ProfileTables } from "./ProfileTables";
import { useProfiles } from "./useProfiles";

/* ================= MATERIAIS ================= */
export function Materials() {
  const [list, setList] = useState<Material[] | null>(null);
  const [error, setError] = useState("");
  const [filter, setFilter] = useState("");
  const [edit, setEdit] = useState<number | "novo" | null>(null);
  const [n, setN] = useState(0);
  useEffect(() => {
    ppeService
      .materials(true)
      .then((r) => setList(r ?? []))
      .catch((e: unknown) => setError(errorText(e)));
  }, [n]);
  if (edit !== null)
    return (
      <EditMaterial
        id={edit === "novo" ? null : edit}
        list={list ?? []}
        onBack={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
        onSaved={(id) => {
          setEdit(id);
          setN((x) => x + 1);
        }}
      />
    );
  const v = filter.trim().toLowerCase();
  const vis = (list ?? []).filter(
    (m) =>
      !v || `${m.code} ${m.description} ${m.caNumber ?? ""} ${m.type}`.toLowerCase().includes(v),
  );
  return (
    <>
      <PageHeader
        title="Materiais e EPIs"
        text="Material e CA no mesmo cadastro: com CA, validade e fabricante vêm da base oficial do Ministério do Trabalho"
      >
        <button className="btn primary" onClick={() => setEdit("novo")}>
          <i className="ti ti-plus" /> Novo material
        </button>
      </PageHeader>
      <Notice text={error} type="warn" />
      <div className="panel-card">
        <div className="f" style={{ maxWidth: 420, marginBottom: 10 }}>
          <input
            value={filter}
            onChange={(e) => setFilter(e.target.value)}
            placeholder="Filtrar por nome, código ou CA"
          />
        </div>
        <div className="rolagem">
          <table className="data-table">
            <thead>
              <tr>
                <th />
                <th>Código</th>
                <th>Material</th>
                <th>CA</th>
                <th>Troca</th>
                <th>Estoque</th>
                <th>Em uso</th>
              </tr>
            </thead>
            <tbody>
              {vis.map((m) => (
                <tr
                  key={m.id}
                  style={{ cursor: "pointer", ...(m.active === false ? { opacity: 0.5 } : {}) }}
                  onClick={() => setEdit(m.id)}
                >
                  <td>
                    <MaterialPhoto m={m} pq />
                  </td>
                  <td className="cod">{m.code}</td>
                  <td>
                    <b>{m.description}</b>
                    <br />
                    <small className="muted">
                      {m.type}
                      {m.caManufacturer ? " · " + m.caManufacturer : ""}
                    </small>
                  </td>
                  <td>
                    <TagCA m={m} />
                  </td>
                  <td>{m.replacementDays ? m.replacementDays + " dias" : "—"}</td>
                  <td>
                    {m.controlsStock ? (
                      <b className={m.minimumStock && (m.stock ?? 0) < m.minimumStock ? "neg" : ""}>
                        {m.stock}
                      </b>
                    ) : (
                      "—"
                    )}
                  </td>
                  <td>{m.inCirculation}</td>
                </tr>
              ))}
              {list && !vis.length ? (
                <tr>
                  <td colSpan={7}>
                    {list.length
                      ? "Nada com esse filtro."
                      : "Nenhum material. Clique em Novo material."}
                  </td>
                </tr>
              ) : null}
              {!list && !error ? (
                <tr>
                  <td colSpan={7}>Carregando…</td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}

/* ================= PERFIS POR CARGO ================= */
export function Profiles() {
  const { data, error, edit, setEdit, setN, exportData } = useProfiles();
  if (edit && data)
    return (
      <EditProfile
        p={edit}
        jobTitles={data.jobTitles}
        onBack={() => setEdit(null)}
        onSaved={() => {
          setEdit(null);
          setN((x) => x + 1);
        }}
      />
    );
  return (
    <>
      <PageHeader
        title="Perfis por cargo"
        text="Cada perfil diz quais itens o cargo usa, quantos e de quanto em quanto tempo trocar. Na entrega, os itens do cargo já aparecem marcados."
      >
        <button
          className="btn ghost"
          onClick={exportData}
          title="Planilha com os itens de cada cargo (abre no Excel)"
        >
          <i className="ti ti-file-spreadsheet" /> Exportar itens por cargo
        </button>
        <button
          className="btn primary"
          onClick={() =>
            setEdit({
              code: "P" + String(Date.now()).slice(-4),
              description: "",
              materials: [],
              jobTitles: [],
            })
          }
        >
          <i className="ti ti-plus" /> Novo perfil
        </button>
      </PageHeader>
      <Notice text={error} type="warn" />
      {data ? (
        <ProfileTables data={data} onEdit={setEdit} />
      ) : !error ? (
        <div className="empty-state">Carregando…</div>
      ) : null}
    </>
  );
}
