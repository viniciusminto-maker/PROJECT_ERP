/* Cadastros › Pessoas: lista com busca, situação, rosto e ordenação; clique abre o cadastro (pessoa/Pessoa.tsx) */
import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import { blobUrl } from "../../service/api";
import { personsService } from "../../service/persons";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { errorText, formatDateBr } from "../../utils/format";

/** item de GET /api/persons (PersonListItemDTO) */
interface Person {
  id: number;
  badge?: number | null;
  payrollCode?: string | null;
  name: string;
  cpf?: string | null;
  company?: string | null;
  department?: string | null;
  jobTitle?: string | null;
  admissionDate?: string | null;
  dismissed: boolean;
  faceId?: number | null;
  hasPhoto: boolean;
  hasDescriptor: boolean;
}
/** GET /api/persons (PersonPageDTO) */
interface Page {
  items: Person[];
  total: number;
  page: number;
  pageSize: number;
  pages: number;
}

const initials = (name: string) => {
  const p = String(name || "")
    .trim()
    .split(/\s+/);
  return (
    p.length >= 2 ? (p[0]?.[0] ?? "") + (p[1]?.[0] ?? "") : String(name || "").slice(0, 2)
  ).toUpperCase();
};
/** mini foto da lista (como no painel antigo): carrega a foto pequena de quem tem; sem foto, as iniciais */
function MiniPhoto({ pk, name, hasPhoto }: { pk: number; name: string; hasPhoto: boolean }) {
  const [url, setUrl] = useState("");
  useEffect(() => {
    if (!hasPhoto) return;
    let alive = true;
    let u = "";
    blobUrl(`/api/persons/${pk}/image?w=76`)
      .then((x) => {
        u = x;
        if (alive) setUrl(x);
        else URL.revokeObjectURL(x);
      })
      .catch(() => {});
    return () => {
      alive = false;
      if (u) URL.revokeObjectURL(u);
    };
  }, [pk, hasPhoto]);
  return (
    <div className="avatar">
      {url ? <img src={url} alt="" loading="lazy" /> : <span>{initials(name)}</span>}
    </div>
  );
}
const cpfFmt = (v?: string | null) => {
  if (!v) return "—";
  const d = String(v).replace(/\D/g, "");
  return d.length === 11
    ? `${d.slice(0, 3)}.${d.slice(3, 6)}.${d.slice(6, 9)}-${d.slice(9)}`
    : String(v);
};

export function Persons() {
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("active");
  const [face, setFace] = useState("");
  const [order, setOrder] = useState<{ sort: string; dir: "asc" | "desc" }>({
    sort: "name",
    dir: "asc",
  });
  const [page, setPage] = useState(1);
  const [data, setData] = useState<Page | null>(null);
  const [msg, setMsg] = useState("");
  const navigate = useNavigate();

  useEffect(() => {
    const t = setTimeout(() => setSearch(q.trim()), 350);
    return () => clearTimeout(t);
  }, [q]);

  useEffect(() => {
    let alive = true;
    personsService
      .list<Page>({
        status,
        q: search,
        face,
        sort: order.sort,
        dir: order.dir,
        page: page,
        pageSize: 50,
      })
      .then((r) => alive && (setData(r), setMsg("")))
      .catch((e) => alive && setMsg(errorText(e)));
    return () => {
      alive = false;
    };
  }, [status, search, face, order, page]);

  const col = (k: string, t: string, cls = "") => (
    <th
      className={"th-ord " + cls + (order.sort === k ? " ativo" : "")}
      title={"Ordenar por " + t}
      onClick={() => {
        setOrder({ sort: k, dir: order.sort === k && order.dir === "asc" ? "desc" : "asc" });
        setPage(1);
      }}
    >
      {t}{" "}
      <i
        className={
          "ti " +
          (order.sort === k
            ? order.dir === "desc"
              ? "ti-sort-descending"
              : "ti-sort-ascending"
            : "ti-arrows-sort")
        }
      />
    </th>
  );

  return (
    <>
      <PageHeader title="Pessoas" text="Cadastro de colaboradores, crachás e biometria facial">
        <Link className="btn primary" to="/persons/new">
          <i className="ti ti-plus" /> Cadastrar
        </Link>
      </PageHeader>
      <div className="filter-bar">
        <Field
          label={
            <>
              Nome / Crachá / CPF{" "}
              <small style={{ fontWeight: 400, color: "var(--text-muted-fg)" }}>
                (aceita nome parcial, sem acento ou com erro de digitação)
              </small>
            </>
          }
          style={{ flex: "2 1 280px" }}
        >
          <input
            type="search"
            value={q}
            onChange={(e) => {
              setQ(e.target.value);
              setPage(1);
            }}
            placeholder="Ex.: vinicius ranzoni, 1241, 448.780…"
            autoComplete="off"
          />
        </Field>
        <Field label="Situação" style={{ flex: "0 0 150px" }}>
          <select
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setPage(1);
            }}
          >
            <option value="all">Todos</option>
            <option value="active">Somente ativos</option>
            <option value="dismissed">Somente desligados</option>
          </select>
        </Field>
        <Field label="Rosto" style={{ flex: "0 0 190px" }}>
          <select
            value={face}
            onChange={(e) => {
              setFace(e.target.value);
              setPage(1);
            }}
          >
            <option value="">Todos</option>
            <option value="with">Com rosto cadastrado</option>
            <option value="without">Sem rosto</option>
          </select>
        </Field>
      </div>
      <Notice text={msg} type="erro" />
      <div className="rolagem">
        {!data && !msg ? <div className="empty-state">Carregando…</div> : null}
        {data && !data.items.length ? (
          <div className="empty-state">
            Nenhuma pessoa encontrada
            {search ? (
              <>
                {" "}
                para &quot;<b>{search}</b>&quot;
              </>
            ) : null}
            .
          </div>
        ) : null}
        {data?.items.length ? (
          <table className="data-table">
            <thead>
              <tr>
                {col("name", "Nome")}
                {col("badge", "Crachá", "col-hide-mobile")}
                {col("cpf", "CPF", "col-hide-mobile")}
                {col("company", "Empresa", "col-hide-mobile")}
                {col("department", "Departamento", "col-hide-mobile")}
                {col("jobTitle", "Cargo", "col-hide-mobile")}
                {col("admissionDate", "Admissão", "col-hide-mobile")}
                {col("face", "Face")}
                {col("dismissed", "Situação")}
                <th>Ações</th>
              </tr>
            </thead>
            <tbody>
              {data.items.map((p) => {
                const pk = p.id;
                const face = p.hasDescriptor ? "verde" : p.hasPhoto ? "amarelo" : "neutro";
                return (
                  <tr
                    key={pk}
                    style={{ cursor: "pointer" }}
                    onClick={() => navigate(`/persons/${pk}`)}
                  >
                    <td>
                      <div className="nome-cell">
                        <MiniPhoto pk={pk} name={p.name} hasPhoto={p.hasPhoto} />
                        <div className="info">
                          <strong>{p.name}</strong>
                          <small>#{pk}</small>
                        </div>
                      </div>
                    </td>
                    <td className="col-hide-mobile">
                      <span style={{ fontFamily: "ui-monospace,monospace" }}>{p.badge || "—"}</span>
                    </td>
                    <td className="col-hide-mobile">{cpfFmt(p.cpf)}</td>
                    <td className="col-hide-mobile">{p.company || "—"}</td>
                    <td className="col-hide-mobile">{p.department || "—"}</td>
                    <td className="col-hide-mobile">{p.jobTitle || "—"}</td>
                    <td className="col-hide-mobile">
                      {p.admissionDate ? formatDateBr(p.admissionDate) : "—"}
                    </td>
                    <td>
                      <span className={"chip " + face}>
                        <i
                          className={
                            "ti " +
                            (p.hasDescriptor
                              ? "ti-check"
                              : p.hasPhoto
                                ? "ti-alert-triangle"
                                : "ti-x")
                          }
                        />{" "}
                        {p.hasDescriptor ? "Com face" : p.hasPhoto ? "Foto sem rosto" : "Sem face"}
                      </span>
                    </td>
                    <td>
                      <span className={"chip " + (p.dismissed ? "vermelho" : "verde")}>
                        {p.dismissed ? "Desligado" : "Ativo"}
                      </span>
                    </td>
                    <td>
                      <Link
                        className="btn-edit-row"
                        to={`/persons/${pk}`}
                        title="Editar"
                        onClick={(e) => e.stopPropagation()}
                      >
                        <i className="ti ti-pencil" />
                      </Link>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        ) : null}
      </div>
      <div className="pager">
        <button
          className="btn ghost"
          disabled={!data || page <= 1}
          onClick={() => setPage(page - 1)}
        >
          <i className="ti ti-chevron-left" /> Anterior
        </button>
        <span className="info">
          {data && data.items.length
            ? `página ${data.page} de ${data.pages} · ${(data.total || 0).toLocaleString("pt-BR")} registros`
            : "—"}
        </span>
        <button
          className="btn ghost"
          disabled={!data || page >= data.pages}
          onClick={() => setPage(page + 1)}
        >
          Próxima <i className="ti ti-chevron-right" />
        </button>
      </div>
    </>
  );
}
