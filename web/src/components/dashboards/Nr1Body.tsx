import type { DashboardFilters } from "../../utils/dashboards/data";
import type { Nr1Data, Nr1State } from "../../model/nr1";
import { Content } from "./Nr1Content";

/** conteúdo do monitor conforme a situação (erro, carregando, sem leituras ou o painel) */
export function Nr1Body({
  error,
  F,
  state,
  data,
  setIsOpen,
  setState,
}: {
  error: string;
  F: DashboardFilters | null;
  state: Nr1State;
  data: { k: string; d?: Nr1Data; erro?: string } | null;
  setIsOpen: (pk: number) => void;
  setState: (f: (e: Nr1State) => Nr1State) => void;
}) {
  let body;
  if (error)
    body = (
      <div className="aviso">
        <i className="ti ti-alert-circle" />
        <span>{error}</span>
      </div>
    );
  else if (!F)
    body = (
      <div className="rel-saida">
        <div className="vazio">
          <i className="ti ti-loader-2" /> Carregando…
        </div>
      </div>
    );
  else if (!state.from || !state.to)
    body = (
      <div className="rel-saida">
        <div className="vazio">Escolha o período.</div>
      </div>
    );
  else if (state.from > state.to)
    body = <div className="aviso">A data inicial não pode ser maior que a final.</div>;
  else if (data?.erro)
    body = (
      <div className="aviso">
        <i className="ti ti-alert-circle" />
        <span>{data.erro}</span>
      </div>
    );
  else if (!data?.d)
    body = (
      <div className="rel-saida">
        <div className="vazio">
          <i className="ti ti-loader-2" /> Carregando leituras…
        </div>
      </div>
    );
  else if (!data.d.summary?.people)
    body = (
      <>
        <div className="aviso info">
          <i className="ti ti-info-circle" />
          <span>
            <b>Nenhuma leitura NR-1 nesta janela.</b>
            <br />
            As leituras nascem quando o colaborador <b>bate o ponto</b> (app do celular ou tela{" "}
            <b>Registrar ponto</b> do site): aproveitando a MESMA foto do reconhecimento facial, o
            sistema mede a feição do momento — triste/tensa derruba, <b>feliz</b> e{" "}
            <b>neutra e estável</b> elevam. Nada de foto é guardado por este recurso.
          </span>
        </div>
        {data.d.warning ? (
          <div className="aviso warn" style={{ marginTop: 10 }}>
            <i className="ti ti-alert-triangle" />
            <span>{data.d.warning}</span>
          </div>
        ) : null}
      </>
    );
  else
    body = (
      <Content
        D={data.d}
        F={F}
        state={state}
        onPerson={setIsOpen}
        onDialog={(j) => setState((e) => ({ ...e, window: j }))}
      />
    );
  return body;
}
