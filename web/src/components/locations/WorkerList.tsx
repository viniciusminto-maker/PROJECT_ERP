import type { LocalWorker } from "../../utils/locations/format";

/** lista de colaboradores com ponto no período (contagem com local e fora da cerca) */
export function WorkerList({
  items,
  outsideOnly,
  withLocationCount,
  outside,
  pk,
  setPk,
}: {
  items: { k: string; items?: LocalWorker[]; erro?: string } | null;
  outsideOnly: boolean;
  withLocationCount: number;
  outside: number;
  pk: number | null;
  setPk: (pk: number) => void;
}) {
  return (
    <div className="doc-card loc-lista">
      <div className="loc-tit">
        {items?.items ? (
          <>
            <b>{items.items.length}</b> colaborador(es)
            {outsideOnly ? " com ponto fora da cerca" : " com ponto"} · {withLocationCount} com
            local
            {outside ? (
              <>
                {" "}
                · <b className="loc-vermelho">{outside} fora da cerca</b>
              </>
            ) : null}
          </>
        ) : (
          "Colaboradores"
        )}
      </div>
      {items?.erro ? (
        <div className="aviso">{items.erro}</div>
      ) : !items?.items ? (
        <div className="doc-vazio">Pesquisando…</div>
      ) : !items.items.length ? (
        <div className="doc-vazio">
          {outsideOnly
            ? "Nenhum ponto fora da cerca no período. 👍"
            : "Nenhum ponto no período com esses filtros."}
        </div>
      ) : (
        items.items.map((x) => (
          <button
            key={x.personId}
            type="button"
            className={"loc-pes" + (x.personId === pk ? " ativo" : "")}
            onClick={() => setPk(x.personId)}
          >
            <b>{x.name}</b>
            <small>
              Crachá {x.badge} · Folha {x.payrollCode ?? "—"}
              {x.department ? " · " + x.department : ""}
            </small>
            <span className="loc-cont">
              <i className="ti ti-map-pin" /> {x.withLocation}/{x.punches}
              {x.outside ? (
                <>
                  {" "}
                  <em className="loc-fora-n" title="fora da cerca">
                    {x.outside} fora
                  </em>
                </>
              ) : x.hasFence ? (
                <>
                  {" "}
                  <i className="ti ti-circle-dashed" title="tem cerca virtual" />
                </>
              ) : null}
            </span>
          </button>
        ))
      )}
    </div>
  );
}
