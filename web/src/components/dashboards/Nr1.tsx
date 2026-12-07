/*
 * NR-1 · monitor do risco psicossocial pela feição no momento do ponto, e a chave por base e empresa (só o master).
 * Rotas do contrato novo: GET /api/nr1/data, /api/nr1/person, /api/nr1/companies, /api/nr1/keys,
 * /api/nr1/term e PUT /api/nr1/keys/{tenant}/{company}. O índice é calculado no servidor (Nr1.java); aqui só se mostra.
 * Indicador de apoio: não é diagnóstico e não pode ser usado para punir ou avaliar desempenho (o aviso fica na tela).
 */
import { PageHeader } from "../common/PageHeader";
import { useNr1 } from "./useNr1";
import { Nr1Body } from "./Nr1Body";
import { Nr1Filters } from "./Nr1Filters";
import { History } from "./Nr1History";
import { SummaryKey } from "./Nr1SummaryKey";
import "../../assets/styles/report.css";

export { Nr1Keys } from "./Nr1Keys";

export function Nr1() {
  const { F, error, state, setState, dates, setDates, data, setN, isOpen, setIsOpen, period } =
    useNr1();
  return (
    <>
      <PageHeader
        title="Risco NR-1 · psicossocial"
        text={
          <>
            Índice de risco à NR-1 pela feição no momento do ponto: feição <b>feliz</b> e feição{" "}
            <b>neutra e estável</b> elevam o índice, feição triste/tensa derruba. O padrão são as{" "}
            <b>últimas 24 horas</b>; para analisar por data ou período use os filtros no fim da tela
            (hoje, esta semana, este mês, este ano)
          </>
        }
      />
      <SummaryKey />
      <Nr1Body
        error={error}
        F={F}
        state={state}
        data={data}
        setIsOpen={setIsOpen}
        setState={setState}
      />
      {F ? (
        <Nr1Filters
          F={F}
          state={state}
          setState={setState}
          dates={dates}
          setDates={setDates}
          setN={setN}
          period={period}
        />
      ) : null}
      {isOpen !== null ? (
        <History pk={isOpen} state={state} onClose={() => setIsOpen(null)} />
      ) : null}
    </>
  );
}
