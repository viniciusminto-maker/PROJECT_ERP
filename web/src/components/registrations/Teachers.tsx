import { Notice } from "../common/Notice";
import { Field } from "../common/Field";
import { formatDateBr, errorText } from "../../utils/format";
import { DAYS, weekdayName } from "../../utils/registrations/others";
import { QuestionDialog, Section } from "./shared";
import { useTeachers } from "./useTeachers";

/** professores que dão esta aula (de hoje em diante) + vincular um professor por dias da semana e período */
export function Teachers({ hId, description }: { hId: number; description: string }) {
  const {
    toast,
    unlink,
    teachers,
    persons,
    error,
    today,
    vp,
    setVp,
    question,
    setQuestion,
    setN,
    askEmployment,
  } = useTeachers(hId);
  return (
    <Section icon="ti-users" title="Professores">
      <Notice text={error} />
      {teachers === null ? (
        error ? null : (
          <div className="empty-state">Carregando…</div>
        )
      ) : teachers.length ? (
        <div className="cad-lista">
          <table>
            <thead>
              <tr>
                <th>Professor</th>
                <th>Dias</th>
                <th>Período</th>
                <th>Aulas</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {teachers.map((p) => (
                <tr key={p.personId}>
                  <td>
                    <b>{p.name}</b> <small className="muted">crachá {p.badge}</small>
                  </td>
                  <td>{[...(p.weekDays ?? [])].sort().map(weekdayName).join(", ")}</td>
                  <td>
                    {formatDateBr(p.from)} a {formatDateBr(p.until)}
                  </td>
                  <td>{p.classCount}</td>
                  <td>
                    <button
                      type="button"
                      className="btn ghost mini"
                      title="Tirar esta aula do professor de hoje em diante"
                      onClick={() =>
                        setQuestion({
                          title: "Desvincular professor",
                          text: `Tirar "${description}" de ${p.name} de hoje (${formatDateBr(today)}) até ${formatDateBr(p.until)}?\nAs aulas passadas continuam como estão.`,
                          ok: "Desvincular",
                          danger: true,
                          action: () =>
                            unlink(p.personId, p.until)
                              .then((j) => {
                                toast(j.message ?? "Desvinculado.");
                                setN((x) => x + 1);
                              })
                              .catch((e: unknown) => toast(errorText(e), "erro")),
                        })
                      }
                    >
                      <i className="ti ti-unlink" /> Desvincular
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <div className="msg-vazio">Nenhum professor com esta aula de hoje em diante.</div>
      )}
      <div className="aulas-box" style={{ marginTop: 12 }}>
        <b>Vincular professor</b>
        <div className="cad-grid">
          <Field label="Professor" className="c6">
            <select
              value={vp.personId}
              onChange={(e) => setVp({ ...vp, personId: e.target.value })}
            >
              <option value="">— escolha —</option>
              {persons.map((p) => (
                <option key={p.personId} value={String(p.personId)}>
                  {p.name} ({p.badge}){p.teacher ? "" : " · não é professor"}
                </option>
              ))}
            </select>
          </Field>
          <Field label="De" className="c3">
            <input
              type="date"
              value={vp.from}
              onChange={(e) => setVp({ ...vp, from: e.target.value })}
            />
          </Field>
          <Field label="Até" className="c3">
            <input
              type="date"
              value={vp.until}
              onChange={(e) => setVp({ ...vp, until: e.target.value })}
            />
          </Field>
        </div>
        <div className="aulas-dias">
          {DAYS.map(([d, t]) => (
            <label key={d} className="ck">
              <input
                type="checkbox"
                checked={vp.weekDays.has(d)}
                onChange={(e) => {
                  const st = new Set(vp.weekDays);
                  if (e.target.checked) st.add(d);
                  else st.delete(d);
                  setVp({ ...vp, weekDays: st });
                }}
              />{" "}
              {t}
            </label>
          ))}
        </div>
        <button type="button" className="btn primary sm" onClick={askEmployment}>
          <i className="ti ti-link" /> Vincular
        </button>
      </div>
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
    </Section>
  );
}
