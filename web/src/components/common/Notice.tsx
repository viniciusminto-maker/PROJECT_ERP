/* Peças comuns das telas — mesma estrutura e classes do painel atual (src/index.html e src/css/*.css) */

/** aviso no corpo da tela: ".aviso" (amarelo), ".aviso info" (azul); erro e ok com as cores do painel atual */
export function Notice({
  text,
  type = "erro",
}: {
  text?: string | null;
  type?: "erro" | "info" | "ok" | "warn";
}) {
  if (!text) return null;
  return (
    <div
      className={"aviso" + (type === "warn" ? "" : " " + type)}
      role={type === "erro" ? "alert" : "status"}
    >
      {text}
    </div>
  );
}
