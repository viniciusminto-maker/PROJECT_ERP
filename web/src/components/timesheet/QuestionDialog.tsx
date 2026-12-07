import { Modal } from "../common/Modal";
import { Buttons, TimesheetModal } from "./TimesheetModal";
import type { Question } from "./types";

/** confirmação; com `tr` usa a janela do tratamento de ponto (as outras telas usam a ".modal") */
export function QuestionDialog({
  p,
  onClose,
  tr,
}: {
  p: Question | null;
  onClose: () => void;
  tr?: boolean;
}) {
  if (p && tr)
    return (
      <TimesheetModal
        title={p.title}
        sub={p.text}
        onClose={onClose}
        buttons={
          <Buttons
            onClose={onClose}
            ok={p.ok}
            danger={p.danger}
            onOk={() => {
              onClose();
              p.action();
            }}
          />
        }
      />
    );
  return (
    <Modal
      title={p?.title ?? ""}
      isOpen={!!p}
      onClose={onClose}
      footer={
        p ? (
          <Buttons
            onClose={onClose}
            ok={p.ok}
            danger={p.danger}
            onOk={() => {
              onClose();
              p.action();
            }}
          />
        ) : undefined
      }
    >
      {p ? <div style={{ margin: 0 }}>{p.text}</div> : null}
    </Modal>
  );
}
