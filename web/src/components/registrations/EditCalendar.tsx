import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { RegistrationNotice } from "./shared";
import { useCalendarEditor } from "./useCalendarEditor";
import { HolidaysTable } from "./HolidaysTable";
import { RecalcDialog, SuggestionsDialog } from "./CalendarDialogs";

export function EditCalendar({
  id,
  onClose,
  onSaved,
}: {
  id: number | null;
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const {
    dirty,
    setDirty,
    canLeave,
    loaded,
    description,
    setDescription,
    holidays,
    setHolidays,
    city,
    setCity,
    citySearch,
    setCitySearch,
    cities,
    setCities,
    carnival,
    setCarnival,
    suggestions,
    setSuggestions,
    recalc,
    setRecalc,
    order,
    change,
    fetchHolidays,
    save,
  } = useCalendarEditor(id, onSaved);
  if (!loaded) return <div className="empty-state">Carregando…</div>;
  return (
    <>
      <PageHeader
        title={id ? `Calendário ${description}` : "Novo calendário"}
        text={
          <>
            Escolha a cidade e clique em <b>Buscar feriados da cidade</b>: os nacionais e estaduais
            vêm da API de feriados e os municipais da base da cidade. Você aprova dia por dia.
          </>
        }
      >
        {dirty ? (
          <span className="cad-sujo">
            <i className="ti ti-point-filled" /> alterações não salvas
          </span>
        ) : null}
        <button className="btn ghost" onClick={() => canLeave() && onClose()}>
          <i className="ti ti-arrow-left" /> Lista
        </button>
        <button className="btn primary" onClick={save}>
          <i className="ti ti-device-floppy" /> Salvar
        </button>
      </PageHeader>
      <div className="panel-card">
        <div className="fgrid">
          <Field label="Nome do calendário *">
            <input
              maxLength={50}
              value={description}
              placeholder="Ex.: MONTE ALTO - SP"
              onChange={(e) => {
                setDescription(e.target.value);
                setDirty(true);
              }}
            />
          </Field>
          <div className="f cal-cidade">
            <label htmlFor="cal-cidade">Cidade (para os feriados estaduais e municipais)</label>
            <input
              id="cal-cidade"
              value={city ? `${city.name} – ${city.state}` : citySearch}
              placeholder="Digite o nome da cidade…"
              autoComplete="off"
              onChange={(e) => {
                setCity(null);
                setCitySearch(e.target.value);
                if (e.target.value.trim().length < 2) setCities(null);
              }}
            />
            {cities && !city ? (
              <div className="cal-sug">
                {cities.length ? (
                  cities.map((c) => (
                    <button
                      type="button"
                      key={c.id}
                      onClick={() => {
                        setCity(c);
                        setCities(null);
                        if (!description.trim())
                          setDescription(`${c.name} - ${c.state}`.slice(0, 50));
                      }}
                    >
                      {c.name} – {c.state}
                    </button>
                  ))
                ) : (
                  <div>Nenhuma cidade.</div>
                )}
              </div>
            ) : null}
          </div>
          <div className="f" style={{ justifyContent: "flex-end" }}>
            <label className="ck">
              <input
                type="checkbox"
                checked={carnival}
                onChange={(e) => setCarnival(e.target.checked)}
              />{" "}
              Incluir Carnaval (ponto facultativo)
            </label>
          </div>
          <div className="f" style={{ justifyContent: "flex-end" }}>
            <button className="btn ghost" onClick={fetchHolidays}>
              <i className="ti ti-calendar-search" /> Buscar feriados da cidade
            </button>
          </div>
        </div>
        <RegistrationNotice info style={{ marginTop: 8 }}>
          <b>Repete todo ano</b> = mesmo dia todos os anos (Natal, Tiradentes…). Feriados móveis
          (Sexta-feira Santa, Carnaval) mudam de data a cada ano: cadastre a data de cada ano, nunca
          como "repete". Corpus Christi é ponto facultativo nacional: só inclua se for feriado
          municipal na sua cidade.
        </RegistrationNotice>
      </div>
      <div className="panel-card">
        <h3>
          <i className="ti ti-calendar-event" /> Feriados{" "}
          <button
            type="button"
            className="h3-action"
            style={{ border: 0, background: "none", font: "inherit" }}
            onClick={() => {
              setHolidays([
                {
                  date: "",
                  repeatsYearly: true,
                  description: "",
                  isNew: true,
                  municipal: !!city,
                },
                ...holidays,
              ]);
              setDirty(true);
            }}
          >
            + Adicionar feriado
          </button>
        </h3>
        <HolidaysTable
          order={order}
          holidays={holidays}
          city={city}
          change={change}
          setHolidays={setHolidays}
          setDirty={setDirty}
        />
      </div>
      {suggestions ? (
        <SuggestionsDialog
          suggestions={suggestions}
          setSuggestions={setSuggestions}
          city={city}
          holidays={holidays}
          setHolidays={setHolidays}
          setDirty={setDirty}
        />
      ) : null}
      {recalc ? <RecalcDialog recalc={recalc} setRecalc={setRecalc} onSaved={onSaved} /> : null}
    </>
  );
}
