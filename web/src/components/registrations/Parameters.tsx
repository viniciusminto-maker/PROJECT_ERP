/*
 * Cadastros › Parâmetros: assistente simples (Modalidade → Regras → Revisão) e, atrás de "Configurações avançadas", o
 * editor completo (eventos, cálculos, banco de horas, mensal e as tabelas de hora extra diurna/noturna). Mesmas rotas e
 * regras do painel atual (src/js/cadastros.js).
 */
import { RegistrationList, WhoUses } from "./shared";
import { ParameterEditor } from "./ParameterEditor";
import { ParameterWizard } from "./ParameterWizard";
import { useParameters } from "./useParameters";

export function Parameters() {
  const { items, error, screen, setScreen, goBack, savedNew, openAdvanced, savedFull, newItem } =
    useParameters();
  if (screen.t === "simples")
    return (
      <ParameterWizard
        key={String(screen.id)}
        id={screen.id}
        onClose={goBack}
        onSavedNew={savedNew}
        onAdvanced={() => openAdvanced(screen.id)}
      />
    );
  if (screen.t === "completo")
    return (
      <ParameterEditor
        key={`${screen.id}-${screen.duplicar}`}
        id={screen.id}
        duplicate={screen.duplicar}
        list={items ?? []}
        onClose={goBack}
        onSaved={savedFull}
      />
    );
  return (
    <RegistrationList
      title="Parâmetros"
      sub="Regras de cálculo, eventos, banco de horas e tabela de hora extra"
      columns={["Código", "Descrição", "Pessoas"]}
      items={items}
      error={error}
      empty="Nenhum parâmetro cadastrado."
      onNewItem={newItem}
      onOpen={(p) => setScreen({ t: "simples", id: p.id })}
      row={(p) => [
        p.code,
        <b key="d">{p.description}</b>,
        <WhoUses key="q" type="parameter" id={p.id} n={p.activeEmployeeCount} />,
      ]}
      action={(p) => (
        <button
          className="btn ghost"
          title="Duplicar"
          aria-label="Duplicar"
          onClick={(e) => {
            e.stopPropagation();
            setScreen({ t: "completo", id: p.id, duplicar: true });
          }}
        >
          <i className="ti ti-copy" />
        </button>
      )}
    />
  );
}
