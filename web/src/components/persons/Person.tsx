/*
 * Cadastros › Pessoas › cadastro (novo ou edição). Mesmas rotas e regras do painel atual (index.html + pessoas-extra.js):
 *   - POST/PUT /api/persons grava os dados; o horário do cadastro muda pela JORNADA (vigência a partir de hoje), não pelo PUT;
 *   - CPF repetido em outro cadastro ativo = duplo vínculo (CPF de 12 dígitos na batida/AFD) — a API recusa sem ele;
 *   - foto: os descritores do rosto são calculados aqui (face-api, mesmos modelos do app); rosto parecido com o de outra
 *     pessoa = a API bloqueia (409) e o RH confirma só se forem pessoas diferentes (gêmeos).
 * Estado e ações em usePerson.ts; peças do formulário em PersonFormParts.tsx; cada bloco em PersonBlock*.tsx.
 */
import { useParams } from "react-router";
import { Notice } from "../common/Notice";
import { routePk } from "../../utils/persons/person";
import { usePerson } from "./usePerson";
import { personFormParts } from "./PersonFormParts";
import { PersonHeader, PersonBlock } from "./PersonHeader";
import { PersonBlockPerson } from "./PersonBlockPerson";
import { PersonBlockWork } from "./PersonBlockWork";
import { PersonBlockWorkday } from "./PersonBlockWorkday";
import { PersonBlockContact } from "./PersonBlockContact";
import { PersonDialogs } from "./PersonDialogs";
import "../../assets/styles/person.css";

/** /persons/new e /persons/:pk — a chave recria a tela ao trocar de pessoa */
export function PersonRoute() {
  const { pk } = useParams();
  const n = routePk(pk);
  return <Person key={n ?? "novo"} pk={n} />;
}

function Person({ pk }: { pk: number | null }) {
  const p = usePerson(pk);
  const f = personFormParts(p);
  return (
    <>
      <div className="modal open cf-pw" id="modal-novo">
        <div className="box">
          <PersonHeader p={p} />
          <Notice text={p.msg} />

          <form
            id="form-novo"
            className="box-body"
            autoComplete="off"
            onSubmit={(e) => e.preventDefault()}
          >
            <PersonBlock p={p} i={0}>
              <PersonBlockPerson p={p} f={f} />
            </PersonBlock>

            <PersonBlock p={p} i={1}>
              <PersonBlockWork p={p} f={f} />
            </PersonBlock>

            <PersonBlock p={p} i={2}>
              <PersonBlockWorkday p={p} f={f} />
            </PersonBlock>

            <PersonBlock p={p} i={3}>
              <PersonBlockContact p={p} f={f} />
            </PersonBlock>
          </form>
        </div>
      </div>

      <PersonDialogs p={p} />
    </>
  );
}
