/* Aulas do professor (src/js/aulas.js): horas-aula escolhidas viram a agenda de aulas usada no cálculo do professor */
import { createPortal } from "react-dom";
import { Field } from "../common/Field";
import { QuestionDialog } from "../timesheet/Dialogs";
import { br, longDay } from "../../utils/persons/extras";
import { useTeacherLessons } from "./useTeacherLessons";
import { LessonsCalendar } from "./LessonsCalendar";

const DAYS: Array<[number, string]> = [
  [1, "Seg"],
  [2, "Ter"],
  [3, "Qua"],
  [4, "Qui"],
  [5, "Sex"],
  [6, "Sáb"],
  [7, "Dom"],
];

export function TeacherLessons({ pk }: { pk: number }) {
  const {
    bands,
    chosen,
    setChosen,
    month,
    setMonth,
    today,
    selected,
    setSelected,
    viewing,
    days,
    setDays,
    period,
    setPeriod,
    replacing,
    setReplacing,
    question,
    setQuestion,
    error,
    lessons,
    account,
    postEntry,
    toRemove,
    clickDay,
  } = useTeacherLessons(pk);
  if (error) return <div className="msg-vazio">{error}</div>;
  const ofDay = viewing ? lessons.filter((a) => a.date === viewing) : [];
  return (
    <div className="aulas-box">
      <div className="aulas-faixas">
        {!bands ? (
          <div className="msg-vazio">Carregando…</div>
        ) : bands.length ? (
          <>
            <b className="aulas-tit">Quais aulas</b>
            {bands.map((x) => (
              <label key={x.id} className="ck">
                <input
                  type="checkbox"
                  checked={chosen.includes(x.id)}
                  onChange={(e) =>
                    setChosen((l) =>
                      e.target.checked ? [...new Set([...l, x.id])] : l.filter((i) => i !== x.id),
                    )
                  }
                />{" "}
                {x.start}–{x.end} · {x.description}{" "}
                <small className="muted">({x.minutes} min)</small>
              </label>
            ))}
          </>
        ) : (
          <div className="msg-vazio">
            Nenhuma hora-aula cadastrada: cadastre em Cadastros › Horas-aula.
          </div>
        )}
      </div>
      <b className="aulas-tit">Quando (clique nos dias)</b>
      <LessonsCalendar
        month={month}
        setMonth={setMonth}
        today={today}
        account={account}
        selected={selected}
        setSelected={setSelected}
        viewing={viewing}
        onDay={clickDay}
      />
      <div className="aulas-lista">
        {viewing ? (
          <div className="aulas-dia">
            <b>{longDay(viewing)}</b>{" "}
            {ofDay.length ? (
              ofDay.map((a) => (
                <span key={a.id} className="tag">
                  {a.sequence}ª {a.start}–{a.end} {a.description}{" "}
                  <button
                    type="button"
                    className="aula-x"
                    title="Tirar esta aula"
                    aria-label="Tirar esta aula"
                    onClick={() => void toRemove({ id: a.id })}
                  >
                    ×
                  </button>
                </span>
              ))
            ) : (
              <small className="muted">sem aula</small>
            )}
          </div>
        ) : (
          <small className="muted">
            Clique num dia para ver as aulas; os dias clicados ficam marcados para lançar.
          </small>
        )}
      </div>
      <details className="aulas-semana" open={!selected.size}>
        <summary>Ou lançar por dias da semana num período</summary>
        <div className="aulas-dias">
          {DAYS.map(([d, t]) => (
            <label key={d} className="ck">
              <input
                type="checkbox"
                checked={days.has(d)}
                onChange={(e) =>
                  setDays((s) => {
                    const c = new Set(s);
                    if (e.target.checked) c.add(d);
                    else c.delete(d);
                    return c;
                  })
                }
              />{" "}
              {t}
            </label>
          ))}
        </div>
        <div className="sa-linha">
          <Field label="De">
            <input
              type="date"
              value={period.from}
              onChange={(e) => setPeriod({ ...period, from: e.target.value })}
            />
          </Field>
          <Field label="Até">
            <input
              type="date"
              value={period.until}
              onChange={(e) => setPeriod({ ...period, until: e.target.value })}
            />
          </Field>
        </div>
        <button
          type="button"
          className="btn ghost sm"
          onClick={() =>
            setQuestion({
              title: "Tirar aulas",
              text: `Tirar todas as aulas de ${br(period.from)} a ${br(period.until)}?`,
              ok: "Tirar as aulas",
              danger: true,
              action: () => void toRemove({ from: period.from, until: period.until }),
            })
          }
        >
          <i className="ti ti-trash" /> Tirar as aulas do período
        </button>
      </details>
      <label className="ck">
        <input
          type="checkbox"
          checked={replacing}
          onChange={(e) => setReplacing(e.target.checked)}
        />{" "}
        Substituir as aulas que já estão nesses dias
      </label>
      <div style={{ display: "flex", gap: 8, flexWrap: "wrap", alignItems: "center" }}>
        <button
          type="button"
          className="btn primary sm"
          disabled={!chosen.length}
          onClick={() => void postEntry()}
        >
          <i className="ti ti-calendar-plus" /> Lançar aulas
        </button>
        <small className="muted">
          {selected.size
            ? `Vai lançar em ${selected.size} dia(s) marcado(s) no calendário.`
            : "Vai lançar nos dias da semana do período (ou marque dias no calendário)."}
        </small>
      </div>
      {/* fora do #modal-novo (camada fixa da tela): a pergunta fica por cima de tudo */}
      {createPortal(
        <QuestionDialog p={question} onClose={() => setQuestion(null)} />,
        document.body,
      )}
    </div>
  );
}
