/* Peças comuns das telas — mesma estrutura e classes do painel atual (src/index.html e src/css/*.css) */
import { cloneElement, isValidElement, useId, type CSSProperties, type ReactNode } from "react";

/** campo de formulário: ".f" com label (o rótulo fica ligado ao campo pelo id) */
export function Field({
  label,
  empty,
  children,
  full,
  className,
  style,
}: {
  label: ReactNode;
  empty?: boolean;
  children: ReactNode;
  full?: boolean;
  className?: string;
  style?: CSSProperties;
}) {
  const generated = useId();
  let id: string | undefined;
  let child = children;
  if (isValidElement<{ id?: string }>(children)) {
    id = children.props.id ?? generated;
    if (!children.props.id) child = cloneElement(children, { id });
  }
  return (
    <div
      className={
        "f" + (full ? " full" : "") + (empty ? " vazio" : "") + (className ? " " + className : "")
      }
      style={style}
    >
      <label htmlFor={id}>{label}</label>
      {child}
    </div>
  );
}
