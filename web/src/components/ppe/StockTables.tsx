/* EPI › Estoque: tabela do saldo por material e a das últimas movimentações */
import { formatDateTimeBr } from "../../utils/format";
import { stockQuantityClass } from "../../utils/ppe/stock";
import { transactionTypeLabel } from "../../utils/ppe/materials";
import type { StockItem, Transaction } from "../../model/ppe";
import { MaterialPhoto } from "./MaterialPhoto";

export function StockTable({ items }: { items: StockItem[] | undefined }) {
  return (
    <div className="rolagem">
      <table className="data-table">
        <thead>
          <tr>
            <th />
            <th>Material</th>
            <th>Quantidade</th>
            <th>Mínimo</th>
            <th>Por almoxarifado</th>
          </tr>
        </thead>
        <tbody>
          {(items ?? []).map((m) => (
            <tr key={m.id}>
              <td>
                <MaterialPhoto m={m} pq />
              </td>
              <td>
                <b>{m.description}</b>
                <br />
                <small className="muted">
                  {m.code}
                  {m.caNumber ? " · CA " + m.caNumber : ""}
                </small>
              </td>
              <td>
                <b className={stockQuantityClass(m)}>{m.quantity}</b>
              </td>
              <td>{m.minimumStock || "—"}</td>
              <td>
                <small>{m.byWarehouse}</small>
              </td>
            </tr>
          ))}
          {items && !items.length ? (
            <tr>
              <td colSpan={5}>Nenhum material com estoque controlado.</td>
            </tr>
          ) : null}
        </tbody>
      </table>
    </div>
  );
}

export function TransactionsTable({ transactions }: { transactions: Transaction[] | undefined }) {
  return (
    <div className="panel-card">
      <h3>
        <i className="ti ti-history" /> Últimas movimentações
      </h3>
      <div className="rolagem">
        <table className="data-table">
          <thead>
            <tr>
              <th>Quando</th>
              <th>Material</th>
              <th>Tipo</th>
              <th>Qtd</th>
              <th>Almox.</th>
              <th>Por</th>
            </tr>
          </thead>
          <tbody>
            {(transactions ?? []).map((t, i) => (
              <tr key={i}>
                <td>{formatDateTimeBr(t.happenedAt)}</td>
                <td>{t.description}</td>
                <td>{transactionTypeLabel(t.type).replace("_", " ")}</td>
                <td className={t.quantity < 0 ? "neg" : "pos"}>
                  {t.quantity > 0 ? "+" : ""}
                  {t.quantity}
                </td>
                <td>
                  {t.warehouse}
                  {t.destinationWarehouse ? " → " + t.destinationWarehouse : ""}
                </td>
                <td>
                  <small>
                    {t.user}
                    {t.notes ? " · " + t.notes : ""}
                  </small>
                </td>
              </tr>
            ))}
            {transactions && !transactions.length ? (
              <tr>
                <td colSpan={6}>Nada ainda.</td>
              </tr>
            ) : null}
          </tbody>
        </table>
      </div>
    </div>
  );
}
