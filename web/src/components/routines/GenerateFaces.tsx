/*
 * Rotinas › Gerar faces para o app. O app só baixa quem tem o DESCRITOR do rosto (os 128 números que o reconhecimento
 * compara); desde a revisão N6 o servidor não manda mais a foto ao aparelho, então quem tem foto e nunca teve o
 * descritor calculado não é reconhecido no app. Esta rotina calcula o descritor a partir da foto já cadastrada, com o
 * MESMO motor do app (face-api 1.7.13, pessoa/rosto.ts), e grava pela mesma rota do cadastro (POST /api/persons/{id}/face),
 * que recusa rosto igual ao de outra pessoa. Roda no navegador de quem abre a tela.
 */
import { useRef, useState } from "react";
import { ApiError } from "../../service/api";
import { personsService } from "../../service/persons";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { errorText } from "../../utils/format";
import { descriptors } from "../../service/faceRecognition";

/** item de GET /api/persons (o que a rotina usa) */
interface PersonListItem {
  id: number;
  name: string;
  badge?: string | number | null;
  hasPhoto?: boolean;
  hasDescriptor?: boolean;
}
interface Page {
  items: PersonListItem[];
  pages: number;
}
interface Row {
  pk: number;
  name: string;
  result: "ok" | "no-face" | "similar" | "error";
  detail?: string;
}

const readBlob = (b: Blob) =>
  new Promise<string>((ok, failure) => {
    const r = new FileReader();
    r.onload = () => ok(String(r.result));
    r.onerror = () => failure(new Error("não foi possível ler a foto"));
    r.readAsDataURL(b);
  });

export function GenerateFaces() {
  const [queue, setQueue] = useState<PersonListItem[] | null>(null);
  const [error, setError] = useState("");
  const [running, setRunning] = useState(false);
  const [done, setDone] = useState(0);
  const [rows, setRows] = useState<Row[]>([]);
  const stop = useRef(false);

  async function findItem() {
    setError("");
    setRows([]);
    setDone(0);
    try {
      const everyone: PersonListItem[] = [];
      for (let page = 1; page < 200; page++) {
        const r = await personsService.list<Page>({
          status: "all",
          face: "without",
          page,
          pageSize: 200,
        });
        everyone.push(...(r.items ?? []));
        if (page >= (r.pages || 1)) break;
      }
      setQueue(everyone.filter((p) => p.hasPhoto));
    } catch (e) {
      setError(errorText(e));
    }
  }

  async function generate() {
    if (!queue?.length) return;
    stop.current = false;
    setRunning(true);
    setDone(0);
    setRows([]);
    for (const p of queue) {
      if (stop.current) break;
      const pk = p.id;
      let row: Row = { pk, name: p.name, result: "error" };
      try {
        const r = await personsService.image(pk, 800);
        const photo = await readBlob(await r.blob());
        const ds = await descriptors(photo);
        if (!ds?.length)
          row = {
            pk,
            name: p.name,
            result: "no-face",
            detail: "nenhum rosto encontrado na foto",
          };
        else {
          await personsService.saveFace(pk, { imageBase64: photo, descriptors: ds });
          row = { pk, name: p.name, result: "ok", detail: `${ds.length} leitura(s)` };
        }
      } catch (e) {
        const msg = errorText(e);
        row = {
          pk,
          name: p.name,
          result: e instanceof ApiError && e.code === "FACE_DUPLICATED" ? "similar" : "error",
          detail: msg,
        };
      }
      setRows((l) => [row, ...l]);
      setDone((n) => n + 1);
    }
    setRunning(false);
  }

  const account = (r: Row["result"]) => rows.filter((l) => l.result === r).length;
  const total = queue?.length ?? 0;
  const LABEL: Record<Row["result"], string> = {
    ok: "Gerado",
    "no-face": "Sem rosto na foto",
    similar: "Parecido com outra pessoa",
    error: "Erro",
  };
  return (
    <>
      <PageHeader
        title="Gerar faces para o app"
        text="Calcula o reconhecimento facial a partir das fotos já cadastradas, para o app reconhecer essas pessoas"
      />
      <div className="panel-card">
        <h3>
          <i className="ti ti-face-id" /> Quem tem foto mas não é reconhecido no app
        </h3>
        <p style={{ margin: "0 0 12px", fontSize: 12.5, color: "var(--text-muted-fg)" }}>
          O app só baixa quem tem o reconhecimento facial calculado. Esta rotina lê cada foto já
          cadastrada, calcula com o mesmo motor do app e grava. Fotos sem rosto visível e rostos
          parecidos com o de outra pessoa ficam de fora (confira no cadastro). Deixe esta tela
          aberta até terminar.
        </p>
        <Notice text={error} />
        <div style={{ display: "flex", gap: 8, flexWrap: "wrap", alignItems: "center" }}>
          <button className="btn ghost" disabled={running} onClick={() => void findItem()}>
            <i className="ti ti-search" /> Procurar
          </button>
          {queue ? (
            <span style={{ fontSize: 12.5 }}>
              <b>{total}</b> pessoa(s) com foto e sem reconhecimento
            </span>
          ) : null}
          <button className="btn pink" disabled={running || !total} onClick={() => void generate()}>
            <i className="ti ti-player-play" /> Gerar faces
          </button>
          {running ? (
            <button
              className="btn ghost"
              onClick={() => {
                stop.current = true;
              }}
            >
              <i className="ti ti-player-stop" /> Parar
            </button>
          ) : null}
        </div>
        {running || rows.length ? (
          <div style={{ marginTop: 14 }}>
            <div className="fp-prog">
              <div className="barra">
                <i style={{ width: (total ? (done / total) * 100 : 0) + "%" }} />
              </div>
            </div>
            <p style={{ fontSize: 12.5, margin: "8px 0" }}>
              {done} de {total} · <b style={{ color: "var(--green-fg)" }}>{account("ok")} gerada(s)</b>{" "}
              · {account("no-face")} sem rosto na foto · {account("similar")} parecida(s) com outra
              pessoa · {account("error")} erro(s)
              {!running && rows.length
                ? " — terminou. O app baixa as faces novas na próxima sincronização (ou em Mais opções › Sincronizar)."
                : ""}
            </p>
          </div>
        ) : null}
      </div>
      {rows.length ? (
        <table className="data-table">
          <thead>
            <tr>
              <th>Colaborador</th>
              <th>Resultado</th>
              <th>Detalhe</th>
            </tr>
          </thead>
          <tbody>
            {rows.slice(0, 500).map((l) => (
              <tr key={l.pk}>
                <td>{l.name}</td>
                <td>
                  <span
                    className={
                      "badge " +
                      (l.result === "ok" ? "with" : l.result === "error" ? "old" : "without")
                    }
                  >
                    {LABEL[l.result]}
                  </span>
                </td>
                <td style={{ fontSize: 12.5 }}>{l.detail}</td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : null}
    </>
  );
}
