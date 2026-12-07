import { useEffect, useState, type ReactNode } from "react";
import { Link, useLocation, useNavigate } from "react-router";
import { PageHeader } from "../common/PageHeader";
import { pct } from "../../utils/documents/format";
import { signaturePhoto } from "../../service/documents";

export function PhotoSignature({ aid, mini }: { aid: number; mini?: boolean }) {
  const [u, setU] = useState<string | null | undefined>(undefined);
  useEffect(() => {
    let url = "";
    let alive = true;
    signaturePhoto(aid)
      .then((r) => r.blob())
      .then((b) => {
        url = URL.createObjectURL(b);
        if (alive) setU(url);
      })
      .catch(() => alive && setU(null));
    return () => {
      alive = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [aid]);
  return u ? (
    <img className={mini ? "doc-mini" : undefined} src={u} alt="Foto na assinatura" />
  ) : (
    <span className="doc-semfoto">
      <i className="ti ti-user" />
    </span>
  );
}
export const Progress = ({ a, t, caption }: { a: number; t: number; caption?: ReactNode }) => (
  <div className="doc-linha">
    {caption ? <span>{caption}</span> : null}
    <div className="doc-prog">
      <i style={{ width: pct(a, t) + "%" }} />
    </div>
    <b>
      {a}/{t}
    </b>
  </div>
);
export const Situation = ({
  status,
  seen,
  short,
}: {
  status: string;
  seen?: string | null;
  short?: boolean;
}) =>
  status === "signed" ? (
    <span className="tag verde">
      <i className="ti ti-check" /> Assinado
    </span>
  ) : seen ? (
    <span className="tag laranja">{short ? "Abriu" : "Abriu, não assinou"}</span>
  ) : (
    <span className="tag">Pendente</span>
  );

const TABS: Array<[string, string, string]> = [
  ["/documents", "ti-chart-pie", "Painel"],
  ["/documents/list", "ti-files", "Documentos"],
  ["/documents/search", "ti-file-search", "Buscar e baixar"],
];
export function Shell({ children }: { children: ReactNode }) {
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const current = pathname.replace(/\/+$/, "");
  return (
    <>
      <PageHeader
        title="Documentos"
        text="Publique documentos para os colaboradores assinarem no app (com foto no momento da assinatura)"
      >
        <Link className="btn primary" to="/documents/publish">
          <i className="ti ti-file-plus" /> Publicar documento
        </Link>
      </PageHeader>
      <div className="doc-abas" role="tablist">
        {TABS.map(([route, icon, text]) => (
          <button
            key={route}
            type="button"
            role="tab"
            aria-selected={current === route}
            className={current === route ? "ativo" : ""}
            onClick={() => navigate(route)}
          >
            <i className={"ti " + icon} /> {text}
          </button>
        ))}
      </div>
      {children}
    </>
  );
}
