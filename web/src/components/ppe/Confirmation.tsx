/* Confirmação de um movimento: leitura facial (fotos) ou senha, depois a assinatura */
import { useState } from "react";
import { Field } from "../common/Field";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";
import { signerLabel } from "../../utils/ppe/files";
import type { ConfirmData, Photos } from "../../model/ppe";
import { Camera } from "./Camera";
import { Signature } from "./Signature";

export function Confirmation({
  title,
  onReady,
  onCancel,
}: {
  title: string;
  onReady: (c: ConfirmData) => void;
  onCancel: () => void;
}) {
  const toast = useToast();
  const [step, setStep] = useState<"modo" | "senha" | "camera" | "assinatura">("modo");
  const [mode, setMode] = useState<"face" | "senha">("face");
  const [password, setPassword] = useState("");
  const [partial, setPartial] = useState<{ mode: "password"; password: string } | Photos | null>(
    null,
  );
  const who = signerLabel(title);
  if (step === "camera")
    return (
      <Camera
        title={title + " — fotos"}
        askItem
        onCancel={onCancel}
        onReady={(f) => {
          setPartial(f);
          setStep("assinatura");
        }}
      />
    );
  if (step === "assinatura" && partial)
    return (
      <Signature
        title={title + " — assinatura"}
        who={who}
        onCancel={() => {
          toast("Sem a assinatura o termo não é concluído.", "erro");
          onCancel();
        }}
        onReady={(a) => onReady({ ...partial, signature: a } as ConfirmData)}
      />
    );
  if (step === "senha")
    return (
      <Modal
        title="Confirmar com a senha"
        isOpen
        width={560}
        onClose={onCancel}
        footer={
          <>
            <button className="btn ghost" onClick={onCancel}>
              Cancelar
            </button>
            <button
              className="btn primary"
              disabled={!password}
              onClick={() => {
                setPartial({ mode: "password", password });
                setStep("assinatura");
              }}
            >
              Confirmar
            </button>
          </>
        }
      >
        <Field label="Sua senha do site">
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            autoFocus
          />
        </Field>
      </Modal>
    );
  return (
    <Modal
      title={title}
      isOpen
      width={560}
      onClose={onCancel}
      footer={
        <>
          <button className="btn ghost" onClick={onCancel}>
            Cancelar
          </button>
          <button
            className="btn primary"
            onClick={() => setStep(mode === "face" ? "camera" : "senha")}
          >
            Continuar
          </button>
        </>
      }
    >
      <div className="epi-conf">
        <label className="epi-conf-op">
          <input type="radio" checked={mode === "face"} onChange={() => setMode("face")} />
          <i className="ti ti-face-id" />
          <span>
            <b>Leitura facial</b>
            <small>Foto do colaborador (conferida com o cadastro) e foto do item</small>
          </span>
        </label>
        <label className="epi-conf-op">
          <input type="radio" checked={mode === "senha"} onChange={() => setMode("senha")} />
          <i className="ti ti-key" />
          <span>
            <b>Senha do almoxarifado</b>
            <small>Você confirma com a sua senha do site</small>
          </span>
        </label>
      </div>
    </Modal>
  );
}
