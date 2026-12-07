import { Field } from "../common/Field";
import { useToast } from "../common/Toast";
import type { rosterPreview, RosterDay } from "../../utils/registrations/rules";
import { DAY_TYPE, OPT_ROSTER, TEMPLATES, templateDays } from "../../utils/registrations/others";
import { RegistrationNotice, EditorHeader, QuestionDialog, Req, Section } from "./shared";
import type { RosterListItem } from "./othersTypes";
import { useRosterEditor } from "./useRosterEditor";
import { formatDayMonthBr } from "../../utils/format";
import { deleteRegistration } from "../../service/registrations";

export function EditRoster({
  id,
  list,
  onClose,
  onSaved,
}: {
  id: number | null;
  list: RosterListItem[];
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const {
    toast,
    dirty,
    setDirty,
    canLeave,
    errors,
    schedules,
    e,
    days,
    setDays,
    question,
    setQuestion,
    saving,
    change,
    changeDay,
    preview,
    save,
  } = useRosterEditor(id, list, onSaved);
  if (!e) return <div className="empty-state">Carregando…</div>;
  return (
    <>
      <EditorHeader
        title={id ? `Escala – ${e.code} ${e.description}` : "Nova escala"}
        dirty={dirty}
        saving={saving}
        onBack={() => canLeave() && onClose()}
        onSave={save}
        onDelete={
          id
            ? () =>
                setQuestion({
                  title: "Excluir escala",
                  text: `Excluir a escala "${e.code} – ${e.description}"?`,
                  ok: "Excluir",
                  danger: true,
                  action: () =>
                    deleteRegistration("rosters", id)
                      .then((r) => {
                        toast(r.message ?? "Excluída.");
                        setDirty(false);
                        onClose();
                      })
                      .catch(errors.mostrar),
                })
            : undefined
        }
      />
      <Section icon="ti-repeat" title="Dados principais">
        <div className="cad-grid">
          <Field label={<Req t="Código" />} className="c2">
            <input
              type="number"
              min={1}
              data-campo="code"
              className={errors.tem("code") ? "erro" : undefined}
              value={String(e.code ?? "")}
              onChange={(x) => change("code", x.target.value)}
            />
          </Field>
          <Field label={<Req t="Descrição" />} className="c5">
            <input
              data-campo="description"
              className={errors.tem("description") ? "erro" : undefined}
              maxLength={80}
              value={String(e.description ?? "")}
              placeholder="Ex.: 12x36 NOTURNO"
              onChange={(x) => change("description", x.target.value)}
            />
          </Field>
          <Field label={<Req t="Início do ciclo (1º dia da sequência)" />} className="c3">
            <input
              type="date"
              value={String(e.start ?? "")}
              onChange={(x) => change("start", x.target.value)}
            />
          </Field>
          <Field label="Horas base (min/mês)" className="c2">
            <input
              type="number"
              min={0}
              value={String(e.baseHours ?? 0)}
              onChange={(x) => change("baseHours", x.target.value)}
            />
          </Field>
          <div className="c6">
            {OPT_ROSTER.slice(0, 4).map(([k, t]) => (
              <label key={k} className="ck">
                <input
                  type="checkbox"
                  checked={!!e[k]}
                  onChange={(x) => change(k, x.target.checked)}
                />{" "}
                {t}
              </label>
            ))}
          </div>
          <div className="c6">
            {OPT_ROSTER.slice(4).map(([k, t]) => (
              <label key={k} className="ck">
                <input
                  type="checkbox"
                  checked={!!e[k]}
                  onChange={(x) => change(k, x.target.checked)}
                />{" "}
                {t}
              </label>
            ))}
          </div>
        </div>
      </Section>
      <Section
        icon="ti-list-numbers"
        title="Sequência de dias"
        dir={
          <>
            Modelos:{" "}
            {TEMPLATES.map(([name, sq]) => (
              <button
                key={name}
                className="btn ghost"
                style={{ marginLeft: 4 }}
                onClick={() =>
                  setQuestion({
                    title: "Aplicar modelo",
                    text: `Substituir a sequência atual pelo modelo ${name}?`,
                    ok: "Aplicar",
                    icon: "ti-list-numbers",
                    action: () => {
                      const hId =
                        days.find((d) => d.scheduleId)?.scheduleId ?? schedules[0]?.id ?? null;
                      setDays(templateDays(sq, hId));
                      if (!String(e.description ?? "").trim()) change("description", name);
                      setDirty(true);
                    },
                  })
                }
              >
                {name}
              </button>
            ))}
          </>
        }
      >
        <RosterDays
          days={days}
          schedules={schedules}
          changeDay={changeDay}
          setDays={setDays}
          setDirty={setDirty}
        />
        <RosterPreview preview={preview} />
      </Section>
      {errors.janela}
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </>
  );
}

/** tabela da sequência de dias (tipo e horário de cada dia) */
function RosterDays({
  days,
  schedules,
  changeDay,
  setDays,
  setDirty,
}: {
  days: RosterDay[];
  schedules: Array<{ id: number; code: number; description: string }>;
  changeDay: (i: number, p: Partial<RosterDay>) => void;
  setDays: (d: RosterDay[]) => void;
  setDirty: (v: boolean) => void;
}) {
  const toast = useToast();
  return (
    <>
      <table className="bh-tab">
        <thead>
          <tr>
            <th style={{ width: 60 }}>Dia</th>
            <th style={{ width: 170 }}>Tipo</th>
            <th>Horário de trabalho</th>
            <th style={{ width: 40 }} />
          </tr>
        </thead>
        <tbody>
          {days.map((d, i) => (
            <tr key={i}>
              <td>
                <b>{i + 1}</b>
              </td>
              <td>
                <select
                  value={d.type}
                  aria-label={`Tipo do dia ${i + 1}`}
                  onChange={(x) => changeDay(i, { type: x.target.value as RosterDay["type"] })}
                >
                  {Object.entries(DAY_TYPE).map(([k, v]) => (
                    <option key={k} value={k}>
                      {v}
                    </option>
                  ))}
                </select>
              </td>
              <td>
                <select
                  value={d.scheduleId ? String(d.scheduleId) : ""}
                  aria-label={`Horário do dia ${i + 1}`}
                  disabled={d.type !== "T"}
                  onChange={(x) =>
                    changeDay(i, { scheduleId: x.target.value ? Number(x.target.value) : null })
                  }
                >
                  <option value="">— horário —</option>
                  {schedules.map((h) => (
                    <option key={h.id} value={String(h.id)}>
                      {h.code} – {h.description}
                    </option>
                  ))}
                </select>
              </td>
              <td>
                <button
                  className="icone btn ghost"
                  title="Remover dia"
                  aria-label="Remover dia"
                  onClick={() =>
                    days.length <= 2
                      ? toast("A escala precisa ter pelo menos 2 dias.", "erro")
                      : (setDays(days.filter((_, k) => k !== i)), setDirty(true))
                  }
                >
                  <i className="ti ti-trash" />
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      <button
        className="btn ghost"
        style={{ marginTop: 8 }}
        onClick={() => {
          setDays([
            ...days,
            { type: "T", scheduleId: days.find((d) => d.scheduleId)?.scheduleId ?? null },
          ]);
          setDirty(true);
        }}
      >
        <i className="ti ti-plus" /> Adicionar dia
      </button>
    </>
  );
}

/** prévia dos próximos dias do ciclo */
function RosterPreview({ preview }: { preview: ReturnType<typeof rosterPreview> }) {
  return (
    <RegistrationNotice info icon="ti-calendar" style={{ marginTop: 12 }}>
      {preview.length ? (
        <>
          Próximos 14 dias:{" "}
          {preview.map((p, k) => (
            <span key={k}>
              {k ? " · " : ""}
              {formatDayMonthBr(p.date)} {p.type === "T" ? "🟢" : p.type === "F" ? "🟣" : "⚪"}
            </span>
          ))}{" "}
          &nbsp; (🟢 trabalho, 🟣 folga, ⚪ descanso)
        </>
      ) : (
        "Informe o início do ciclo para ver a prévia."
      )}
    </RegistrationNotice>
  );
}
