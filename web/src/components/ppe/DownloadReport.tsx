/* Botão de download (⤓): menu com Excel ou PDF (com as fotos dos itens) do relatório da tela */
import { useDownloadReport } from "./useDownloadReport";

export function DownloadReport({
  type,
  params,
  before,
}: {
  type: "panel" | "stock" | "movements";
  params?: () => Record<string, string>;
  before?: () => Promise<Record<string, string> | null>;
}) {
  const { menu, setMenu, busy, go } = useDownloadReport(type, params, before);
  return (
    <>
      <button
        className="btn ghost epi-baixar"
        disabled={busy}
        title="Baixar relatório (Excel ou PDF)"
        onClick={(e) => {
          e.stopPropagation();
          const r = e.currentTarget.getBoundingClientRect();
          setMenu(
            menu ? null : { top: r.bottom + 6, right: Math.max(8, window.innerWidth - r.right) },
          );
        }}
      >
        <i className={"ti " + (busy ? "ti-loader-2" : "ti-download")} />
      </button>
      {menu ? (
        <div
          className="epi-baixar-menu"
          style={{ top: menu.top, right: menu.right }}
          onClick={(e) => e.stopPropagation()}
        >
          <small>Baixar relatório</small>
          <button onClick={() => void go("xlsx")}>
            <i className="ti ti-file-spreadsheet" /> Excel (.xlsx)
          </button>
          <button onClick={() => void go("pdf")}>
            <i className="ti ti-file-type-pdf" /> PDF com as fotos dos itens
          </button>
        </div>
      ) : null}
    </>
  );
}
