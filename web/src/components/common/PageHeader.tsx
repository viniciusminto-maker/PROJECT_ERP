/* Peças comuns das telas — mesma estrutura e classes do painel atual (src/index.html e src/css/*.css) */
import type { ReactNode } from "react";

/** título da tela: ".page-head" com h2 e p; ações à direita */
export function PageHeader({
  title,
  text,
  children,
}: {
  title: ReactNode;
  text?: ReactNode;
  children?: ReactNode;
}) {
  return (
    <div className="page-head">
      <div>
        <h2>{title}</h2>
        {text ? <p>{text}</p> : null}
      </div>
      {children ? (
        <div style={{ display: "flex", gap: 8, flexWrap: "wrap", alignItems: "center" }}>
          {children}
        </div>
      ) : null}
    </div>
  );
}
