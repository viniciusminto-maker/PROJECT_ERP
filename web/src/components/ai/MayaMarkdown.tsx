/* markdown simples: **negrito**, `código`, listas "1." e "-" e quebras de linha (sem HTML: tudo vira elemento React) */
import type { ReactNode } from "react";

function decorate(t: string): ReactNode[] {
  return t
    .split(/(\*\*[^*]+\*\*|`[^`]+`)/g)
    .map((p, i) =>
      p.startsWith("**") && p.endsWith("**") && p.length > 4 ? (
        <b key={i}>{p.slice(2, -2)}</b>
      ) : p.startsWith("`") && p.endsWith("`") && p.length > 2 ? (
        <code key={i}>{p.slice(1, -1)}</code>
      ) : (
        p
      ),
    );
}
export function Md({ t }: { t: string }) {
  const rows = t.replace(/\n{2,}/g, "\n").split("\n");
  return (
    <>
      {rows.map((l, i) => {
        const n = /^\s*(\d+)\.\s+(.*)$/.exec(l);
        const b = /^\s*[-•*]\s+(.*)$/.exec(l);
        if (n)
          return (
            <div key={i} className="ia-li">
              <span>{n[1]}.</span>
              <div>{decorate(n[2] ?? "")}</div>
            </div>
          );
        if (b)
          return (
            <div key={i} className="ia-li">
              <span>•</span>
              <div>{decorate(b[1] ?? "")}</div>
            </div>
          );
        return (
          <span key={i}>
            {decorate(l)}
            {i < rows.length - 1 ? <br /> : null}
          </span>
        );
      })}
    </>
  );
}
