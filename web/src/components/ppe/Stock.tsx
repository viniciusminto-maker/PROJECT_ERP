/* EPI › Estoque: saldo por almoxarifado, entrada, inventário (com termo), descarte e transporte (com fotos/senha e termo) */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { onlyActive } from "../../utils/ppe/materials";
import { DownloadReport } from "./DownloadReport";
import { Inventory } from "./Inventory";
import { StockTable, TransactionsTable } from "./StockTables";
import { Disposal, Entry, Transport } from "./StockDialogs";
import { ExportOptions, Warehouses } from "./StockSettings";
import { useStock } from "./useStock";

export function Stock() {
  const {
    toast,
    supportData,
    warehouse,
    setWarehouse,
    data,
    error,
    dialog,
    setDialog,
    inventory,
    setInventory,
    reload,
    register,
    element,
    askExport,
    exportOptions,
    endExport,
  } = useStock();

  if (inventory !== null && supportData)
    return (
      <Inventory
        supportData={supportData}
        initialWarehouse={inventory}
        onBack={() => {
          setInventory(null);
          reload();
        }}
      />
    );
  return (
    <>
      <PageHeader
        title="Estoque"
        text="Entrada de materiais, inventário de cada almoxarifado, descarte, transporte entre almoxarifados e o histórico"
      >
        <button className="btn primary" onClick={() => setDialog("entrada")}>
          <i className="ti ti-package-import" /> Entrada
        </button>
        <button
          className="btn ghost"
          onClick={() => setInventory(warehouse || (onlyActive(supportData)[0]?.code ?? "1"))}
        >
          <i className="ti ti-list-check" /> Inventário
        </button>
        <button className="btn ghost" onClick={() => setDialog("descarte")}>
          <i className="ti ti-trash-x" /> Descarte
        </button>
        <button
          className="btn ghost"
          onClick={() =>
            onlyActive(supportData).length < 2
              ? toast(
                  "Cadastre pelo menos dois almoxarifados (botão Almoxarifados) para transportar entre eles.",
                  "erro",
                )
              : setDialog("transporte")
          }
        >
          <i className="ti ti-truck" /> Transporte
        </button>
        <button className="btn ghost" onClick={() => setDialog("almox")}>
          <i className="ti ti-building-warehouse" /> Almoxarifados
        </button>
        <DownloadReport type="stock" params={() => ({ warehouse })} before={askExport} />
      </PageHeader>
      <Notice text={error} type="warn" />
      <div className="panel-card">
        <Field label="Almoxarifado" style={{ maxWidth: 320, marginBottom: 10 }}>
          <select value={warehouse} onChange={(e) => setWarehouse(e.target.value)}>
            <option value="">Todos</option>
            {onlyActive(supportData).map((a) => (
              <option key={a.code} value={a.code}>
                {a.code} — {a.description}
              </option>
            ))}
          </select>
        </Field>
        <StockTable items={data?.items} />
      </div>
      <TransactionsTable transactions={data?.transactions} />

      {dialog === "entrada" && supportData ? (
        <Entry
          supportData={supportData}
          warehouse={warehouse}
          onClose={() => setDialog(null)}
          onDone={() => {
            setDialog(null);
            reload();
          }}
        />
      ) : null}
      {dialog === "descarte" && supportData ? (
        <Disposal
          supportData={supportData}
          warehouse={warehouse || (onlyActive(supportData)[0]?.code ?? "1")}
          onClose={() => setDialog(null)}
          onRegister={(c) => {
            setDialog(null);
            register(c, "Descarte");
          }}
        />
      ) : null}
      {dialog === "transporte" && supportData ? (
        <Transport
          supportData={supportData}
          onClose={() => setDialog(null)}
          onRegister={(c) => {
            setDialog(null);
            register(c, "Transporte");
          }}
        />
      ) : null}
      {dialog === "almox" && supportData ? (
        <Warehouses
          supportData={supportData}
          onClose={() => setDialog(null)}
          onDone={() => {
            setDialog(null);
            reload();
          }}
        />
      ) : null}
      {exportOptions && supportData ? (
        <ExportOptions supportData={supportData} screenWarehouse={warehouse} onEnd={endExport} />
      ) : null}
      {element}
    </>
  );
}
