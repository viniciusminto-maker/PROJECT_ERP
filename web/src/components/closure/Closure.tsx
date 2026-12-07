/*
 * Rotinas › Fechamento de período. Mesmas rotas e regras do painel atual (src/js/fechamento.js):
 *   - fecha banco de horas e resumo de cada empresa (processamento em segundo plano: a tela acompanha o progresso);
 *   - não existe fechamento sem troca de período: o próximo começa no dia seguinte à data final;
 *   - quitar banco de horas vem DESMARCADO no fechamento (o saldo segue como verba de banco pelo parâmetro);
 *   - datas que pulam dias pedem confirmação explícita (a API devolve 409 com o "pulo");
 *   - reabrir é só para consulta: alterou algo, feche de novo (novo fechamento substitui o anterior).
 */
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Modal } from "../common/Modal";
import { QuestionDialog } from "../timesheet/Dialogs";
import { useClosure } from "./useClosure";
import { CompanyCard } from "./CompanyCard";
import { CloseDialog } from "./CloseDialog";
import { BatchDialog } from "./BatchDialog";
import { PeriodDialog, SkipDialog } from "./PeriodDialogs";
import { HourBankDialog } from "./HourBankDialog";
import { UndoDialog } from "./UndoDialog";
import { History } from "./History";
import { dialogBody, type ClosureTab, type Company } from "./types";
import "../../assets/styles/closure.css";

export { OverduePeriodNotice } from "./OverduePeriodNotice";

function Tabs({ tab, onTab }: { tab: ClosureTab; onTab: (t: ClosureTab) => void }) {
  return (
    <div className="cad-abas" role="tablist">
      <button
        role="tab"
        aria-selected={tab === "open"}
        className={tab === "open" ? "ativa" : ""}
        onClick={() => onTab("open")}
      >
        <i className="ti ti-lock-open" /> Períodos abertos
      </button>
      <button
        role="tab"
        aria-selected={tab === "history"}
        className={tab === "history" ? "ativa" : ""}
        onClick={() => onTab("history")}
      >
        <i className="ti ti-history" /> Histórico de fechamentos
      </button>
    </div>
  );
}

function BatchBar({
  all,
  nSelected,
  selectedPeople,
  onToggleAll,
  onOpenBatch,
}: {
  all: boolean;
  nSelected: Company[];
  selectedPeople: number;
  onToggleAll: () => void;
  onOpenBatch: () => void;
}) {
  return (
    <div className="fp-lote">
      <label className="ck">
        <input type="checkbox" checked={all} onChange={onToggleAll} /> Selecionar todas
      </label>
      <span>
        {nSelected.length
          ? `${nSelected.length} empresa(s) · ${selectedPeople} colaborador(es)`
          : "Marque as empresas para fechar ao mesmo tempo."}
      </span>
      <button className="btn primary" disabled={!nSelected.length} onClick={onOpenBatch}>
        <i className="ti ti-lock" /> Fechar selecionadas
        {nSelected.length ? ` (${nSelected.length})` : ""}
      </button>
    </div>
  );
}

export function Closure() {
  const c = useClosure();
  const { data, msg, tab, items, dialog, skipPrompt, alertMsg, setDialog, setAlertMsg } = c;

  return (
    <>
      <PageHeader
        title="Fechamento de período"
        text="Fecha o período de apuração de cada empresa, quita banco de horas e reabre períodos quando é preciso tratar o anterior."
      >
        <button className="btn ghost" onClick={c.reload}>
          <i className="ti ti-refresh" /> Atualizar
        </button>
      </PageHeader>
      <Tabs tab={tab} onTab={c.setTab} />
      <Notice type="warn" text={msg} />
      {!data && !msg ? <div className="empty-state">Carregando…</div> : null}

      {data && tab === "history" ? (
        <History
          companies={items}
          onBack={c.goBack}
          onChanged={c.reload}
          onAlert={setAlertMsg}
          onQuestion={c.setQuestion}
        />
      ) : null}

      {data && tab === "open" ? (
        <>
          {!data.engineAvailable ? (
            <div className="tr-aviso-motor">
              <i className="ti ti-info-circle" />
              <span>
                O motor de cálculo ainda está em migração: o fechamento usa os eventos já calculados
                e fecha banco de horas e resumo com as rotinas originais.
              </span>
            </div>
          ) : null}
          {items.length > 1 ? (
            <BatchBar
              all={c.all}
              nSelected={c.nSelected}
              selectedPeople={c.selectedPeople}
              onToggleAll={c.toggleAll}
              onOpenBatch={c.openBatch}
            />
          ) : null}
          {!items.length ? <div className="empty-state">Nenhuma empresa.</div> : null}
          <div className="fp-lista">
            {items.map((e) => (
              <CompanyCard
                key={e.id}
                e={e}
                job={(e.job && c.jobs[String(e.job.id)]) || e.job}
                multiple={items.length > 1}
                selected={c.sel.has(e.id)}
                onSelect={(checked) => c.toggleSelected(e.id, checked)}
                onClose={() => void c.toggleOpen(e)}
                onHourBank={() => void c.openHourBank(e)}
                onUndo={() => setDialog({ t: "undo", e })}
                onPeriod={() => setDialog({ t: "period", e })}
                onBack={c.goBack}
                onPrevious={() => c.openPrevious(e)}
              />
            ))}
          </div>
        </>
      ) : null}

      {dialog?.t === "close" ? (
        <CloseDialog
          e={dialog.e}
          hourBank={dialog.hourBank}
          onClose={() => setDialog(null)}
          onSend={c.closeOne}
        />
      ) : null}
      {dialog?.t === "batch" ? (
        <BatchDialog
          list={dialog.list}
          hourBanks={dialog.hourBanks}
          today={data?.today ?? undefined}
          onClose={() => setDialog(null)}
          onSend={(settle, publish) => c.closeBatch(dialog.list, dialog.hourBanks, settle, publish)}
        />
      ) : null}
      {dialog?.t === "period" ? (
        <PeriodDialog
          e={dialog.e}
          onClose={() => setDialog(null)}
          onSend={(start, end) => c.changePeriod(dialog.e, start, end)}
        />
      ) : null}
      {dialog?.t === "hourBank" ? (
        <HourBankDialog
          hourBank={dialog.hourBank}
          onClose={() => setDialog(null)}
          onGoToClose={() => {
            const e = dialog.e;
            setDialog(null);
            void c.toggleOpen(e);
          }}
        />
      ) : null}
      {dialog?.t === "undo" ? (
        <UndoDialog e={dialog.e} onClose={() => setDialog(null)} onAlert={setAlertMsg} />
      ) : null}

      {skipPrompt ? (
        <SkipDialog
          p={skipPrompt}
          onClose={() => c.setSkipPrompt(null)}
          onContinue={c.continueSkip}
        />
      ) : null}
      <QuestionDialog p={c.question} onClose={() => c.setQuestion(null)} />
      <Modal
        title={alertMsg?.title ?? ""}
        isOpen={!!alertMsg}
        onClose={() => setAlertMsg(null)}
        width={640}
        footer={
          <button className="btn primary" onClick={() => setAlertMsg(null)} autoFocus>
            Ok
          </button>
        }
      >
        <div
          style={{
            ...dialogBody,
            whiteSpace: typeof alertMsg?.text === "string" ? "pre-line" : undefined,
          }}
        >
          {alertMsg?.text}
        </div>
      </Modal>
    </>
  );
}
