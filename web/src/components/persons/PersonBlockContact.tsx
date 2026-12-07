/* Cadastro de pessoa › bloco 4 (Contato): telefones e e-mail, férias/afastamentos, cerca virtual e mensagens do app */
import { Situations } from "./Sections";
import { VirtualFence, AppMessages } from "./Extras";
import type { PersonState } from "./usePerson";
import type { PersonFormParts } from "./PersonFormParts";

export function PersonBlockContact({ p, f }: { p: PersonState; f: PersonFormParts }) {
  const { pk, setWorkdayVersion } = p;
  const { entry } = f;
  return (
    <>
      <section className="fs" style={{ order: 0 }}>
        <h4>
          <i className="ti ti-phone" /> Contato
        </h4>
        <div className="fgrid">
          {entry("phoneAreaCode", "DDD tel", { maxLength: 2, inputMode: "numeric" }, true)}
          {entry("phone", "Telefone", { maxLength: 10, inputMode: "tel" })}
          {entry("mobileAreaCode", "DDD celular", { maxLength: 2, inputMode: "numeric" }, true)}
          {entry("mobile", "Celular", { maxLength: 11, inputMode: "tel" })}
          {entry("email", "E-mail", { type: "email", maxLength: 100 }, false, true)}
        </div>
      </section>
      <section className="fs" data-px="situacoes" style={{ order: 1 }}>
        <h4>
          <i className="ti ti-beach" /> Férias, afastamentos e desligamento
        </h4>
        {pk ? (
          <Situations pk={pk} onChanged={() => setWorkdayVersion((v) => v + 1)} />
        ) : (
          <small style={{ color: "var(--text-muted-fg)" }}>
            Salve o cadastro primeiro; depois dá para lançar férias e afastamentos aqui mesmo.
          </small>
        )}
      </section>
      <section className="fs" data-px="cerca" style={{ order: 2 }}>
        <h4>
          <i className="ti ti-circle-dashed" /> Cerca virtual (local do ponto)
        </h4>
        {pk ? (
          <VirtualFence pk={pk} />
        ) : (
          <div className="msg-vazio">Salve o colaborador para definir a cerca virtual.</div>
        )}
      </section>
      <section className="fs" data-px="mensagens" style={{ order: 3 }}>
        <h4>
          <i className="ti ti-message-2" /> Mensagens para o app
        </h4>
        {pk ? (
          <AppMessages pk={pk} />
        ) : (
          <div className="msg-vazio">
            Salve o colaborador para poder mandar mensagens para ele no app.
          </div>
        )}
      </section>
    </>
  );
}
