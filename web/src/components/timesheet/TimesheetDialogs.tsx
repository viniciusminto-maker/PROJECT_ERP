/* ---------- janelas do tratamento de ponto ---------- */
import { Search } from "./Search";
import { IncludeBatch } from "./IncludeBatch";
import { FixPunch } from "./FixPunch";
import { Swap, Posting, Restore, ApproveSuggestions } from "./DayDialogs";
import { Allowance } from "./Allowance";
import { OnCall } from "./OnCall";
import { QuestionDialog } from "./QuestionDialog";
import { TimesheetModal } from "./TimesheetModal";
import type { useTimesheet } from "./useTimesheet";

export function TimesheetDialogs({ s }: { s: ReturnType<typeof useTimesheet> }) {
  const { dialog, options, grid, c, pk, setDialog } = s;
  const close = () => setDialog(null);
  return (
    <>
      {dialog?.t === "search" ? (
        <Search
          list={s.list}
          onChoose={(i) => {
            setDialog(null);
            s.handleOpen(i);
          }}
          onClose={close}
        />
      ) : null}
      {dialog?.t === "include" && options ? (
        <IncludeBatch
          request={dialog.request}
          options={options}
          onNew={s.newJustification}
          onClose={close}
          onStore={(justification, days) =>
            s.storeInclusion(justification, days, dialog.request.focus)
          }
        />
      ) : null}
      {dialog?.t === "fix" && options ? (
        <FixPunch
          punch={dialog.punch}
          day={dialog.day}
          pk={pk}
          options={options}
          onNew={s.newJustification}
          execute={s.execute}
          call={s.call}
          onInclude={() => s.include([dialog.day], dialog.day)}
          onClose={close}
        />
      ) : null}
      {dialog?.t === "change" && options ? (
        <Swap
          field={dialog.field}
          dates={s.selectedDates}
          summary={s.summary}
          pk={pk}
          options={options}
          execute={s.execute}
          onClose={close}
        />
      ) : null}
      {dialog?.t === "allowance" && options && grid ? (
        <Allowance
          days={grid.days.filter((d) => s.sel.has(d.date))}
          summary={s.summary}
          pk={pk}
          options={options}
          execute={s.execute}
          onClose={close}
        />
      ) : null}
      {dialog?.t === "posting" && options ? (
        <Posting
          dates={s.selectedDates}
          summary={s.summary}
          pk={pk}
          options={options}
          execute={s.execute}
          onClose={close}
        />
      ) : null}
      {dialog?.t === "restore" ? (
        <Restore
          dates={s.selectedDates}
          summary={s.summary}
          pk={pk}
          execute={s.execute}
          onClose={close}
        />
      ) : null}
      {dialog?.t === "onCall" && c ? (
        <OnCall
          pk={pk}
          name={c.name}
          selected={s.selectedDates}
          start={s.start}
          end={s.end}
          execute={s.execute}
          call={s.call}
          onChanged={s.reload}
          onClose={close}
        />
      ) : null}
      {dialog?.t === "approve" && options ? (
        <ApproveSuggestions
          text={dialog.text}
          options={options}
          onNew={s.newJustification}
          onClose={close}
          onApprove={(j) => void s.approve(dialog.items, j)}
        />
      ) : null}

      <QuestionDialog tr p={s.question} onClose={() => s.setQuestion(null)} />
      {s.alertMsg ? (
        <TimesheetModal
          title={s.alertMsg.title}
          sub={<span style={{ whiteSpace: "pre-line" }}>{s.alertMsg.text}</span>}
          onClose={() => s.setAlertMsg(null)}
          buttons={
            <>
              <button className="btn ghost" onClick={() => s.setAlertMsg(null)}>
                Cancelar
              </button>
              <button className="btn primary" onClick={() => s.setAlertMsg(null)} autoFocus>
                Entendi
              </button>
            </>
          }
        />
      ) : null}
    </>
  );
}
