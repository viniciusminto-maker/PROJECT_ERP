/* Resultado de um movimento: mensagem e, se concluiu, o botão do termo */
import { errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { openTerm } from "./files";

export function Result({
  r,
  onClose,
}: {
  r: { title: string; text: string; term?: number } | null;
  onClose: () => void;
}) {
  const toast = useToast();
  return (
    <Modal
      title={r?.title ?? ""}
      isOpen={!!r}
      width={560}
      onClose={onClose}
      footer={
        r?.term ? (
          <>
            <button className="btn ghost" onClick={onClose}>
              Fechar
            </button>
            <button
              className="btn primary"
              onClick={() => {
                const id = r.term ?? 0;
                onClose();
                openTerm(id).catch((e: unknown) => toast(errorText(e), "erro"));
              }}
            >
              Abrir o termo
            </button>
          </>
        ) : (
          <button className="btn primary" onClick={onClose}>
            Entendi
          </button>
        )
      }
    >
      {r?.term ? (
        <div className="epi-ok">
          <i className="ti ti-circle-check" />
          <p>{r.text}</p>
        </div>
      ) : (
        <p style={{ margin: 0, whiteSpace: "pre-line" }}>{r?.text}</p>
      )}
    </Modal>
  );
}
