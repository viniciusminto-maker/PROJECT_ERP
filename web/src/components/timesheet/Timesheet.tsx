/*
 * Rotinas › Tratamento de ponto: a grade do período de um colaborador (batidas, eventos, totais) e as correções.
 * Mesmas regras do painel atual (src/js/tratamento.js): batida do relógio nunca é apagada (Portaria 671: fica
 * desconsiderada), inclusão exige justificativa, período já fechado pede confirmação antes da primeira alteração.
 */
import { Notice } from "../common/Notice";
import { useTimesheet } from "./useTimesheet";
import { TimesheetHeader } from "./TimesheetHeader";
import { PeriodNotices } from "./PeriodNotices";
import { Dashboard } from "./Dashboard";
import { SuggestionsBar } from "./SuggestionsBar";
import { ActionsBar } from "./ActionsBar";
import { GridTable } from "./GridTable";
import { PunchMenu } from "./PunchMenu";
import { TimesheetDialogs } from "./TimesheetDialogs";
import "../../assets/styles/timesheet.css";

export function Timesheet() {
  const s = useTimesheet();
  const { list, listError, grid, loading, response, request, sel, selectedDates, menu, gridEl } = s;

  /* ---------- tela ---------- */
  const noSelection = !sel.size || !grid || loading;

  return (
    <>
      <TimesheetHeader
        c={s.c}
        idx={s.idx}
        count={list.length}
        pk={s.pk}
        photo={s.photo}
        start={s.start}
        end={s.end}
        onStart={s.setStart}
        onEnd={s.setEnd}
        onNavigate={s.navigateTo}
        onSearch={() => s.setDialog({ t: "search" })}
        onCompanyPeriod={s.companyPeriod}
        onLoad={s.loadPeriod}
      />

      <Notice text={listError} />
      <PeriodNotices grid={grid} start={s.start} />

      {grid ? <Dashboard grid={grid} /> : null}

      {s.sugs?.size ? (
        <SuggestionsBar
          sugs={s.sugs}
          onApprove={s.requestApproval}
          onReject={s.rejectSuggestions}
        />
      ) : null}

      <ActionsBar
        hasGrid={!!grid}
        loading={loading}
        noSelection={noSelection}
        everyone={s.everyone}
        selCount={sel.size}
        fm={request?.showDisregarded ?? true}
        onToggleAll={s.toggleAll}
        onInclude={() => s.include(selectedDates, selectedDates[0] ?? "")}
        onDaysAction={s.daysAction}
        onOnCall={() => s.setDialog({ t: "onCall" })}
        onSuggest={s.suggest}
        onToggleFm={s.toggleFm}
        onCalculate={s.calculate}
      />

      <div ref={gridEl} className={"tr-grade" + (loading ? " tr-recarregando" : "")}>
        {response?.error && !loading ? (
          <div className="aviso" style={{ margin: 14 }}>
            Erro ao carregar: {response.error}
          </div>
        ) : null}
        {!grid ? (
          <div className="empty-state" style={{ padding: 40 }}>
            {loading ? (
              "Carregando…"
            ) : list.length || listError ? (
              <>
                Escolha um colaborador em <b>Buscar outros</b>.
              </>
            ) : (
              "Carregando colaboradores…"
            )}
          </div>
        ) : (
          <GridTable
            grid={grid}
            fm={request?.showDisregarded ?? true}
            sel={sel}
            sugs={s.sugs}
            openItems={s.openItems}
            editing={s.editing}
            options={s.options}
            everyone={s.everyone}
            onAll={s.toggleAll}
            onToggleDay={s.toggleDay}
            onOpen={s.toggleOpenItem}
            onEdit={(field, day) => s.setEditing({ field, day })}
            onCancelEdit={() => s.setEditing(null)}
            onConfirmEdit={s.confirmInline}
            onPunch={s.openPunchMenu}
            onEvent={s.eventClick}
          />
        )}
      </div>

      {menu ? (
        <PunchMenu menu={menu} onClose={() => s.setMenu(null)} onAction={s.punchAction} />
      ) : null}

      <TimesheetDialogs s={s} />
    </>
  );
}
