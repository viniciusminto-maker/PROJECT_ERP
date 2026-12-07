import type { CSSProperties, ReactNode } from "react";

/** aviso igual ao do painel antigo: ícone + texto (amarelo; "info" = azul) */
export function IconNotice({
  children,
  info,
  style,
}: {
  children: ReactNode;
  info?: boolean;
  style?: CSSProperties;
}) {
  return (
    <div className={"aviso" + (info ? " info" : "")} style={style}>
      <i className={"ti " + (info ? "ti-info-circle" : "ti-alert-triangle")} />
      <span>{children}</span>
    </div>
  );
}
