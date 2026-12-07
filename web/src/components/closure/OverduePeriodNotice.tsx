/* ---------- ao entrar: atualiza o resumo do período em segundo plano e avisa período vencido (uma vez por sessão) ---------- */
import { useEffect, useState } from "react";
import { useNavigate } from "react-router";
import { closureService } from "../../service/closure";
import { Modal } from "../common/Modal";
import { formatDateBr } from "../../utils/format";
import { dialogBody, type Company } from "./types";

export function OverduePeriodNotice() {
  const navigate = useNavigate();
  const [expired, setExpired] = useState<Array<Pick<Company, "name" | "start" | "end">>>([]);
  useEffect(() => {
    const t = setTimeout(() => {
      try {
        if (sessionStorage.getItem("fech_auto")) return;
        sessionStorage.setItem("fech_auto", "1");
      } catch {
        /* sem armazenamento: roda mesmo assim */
      }
      closureService
        .auto()
        .then((j) => setExpired(j.expired ?? []))
        .catch(() => {}); // sem permissão: ignora
    }, 1500);
    return () => clearTimeout(t);
  }, []);
  return (
    <Modal
      title="Período de apuração vencido"
      isOpen={expired.length > 0}
      onClose={() => setExpired([])}
      width={640}
      footer={
        <>
          <button className="btn ghost" onClick={() => setExpired([])}>
            Depois
          </button>
          <button
            className="btn primary"
            onClick={() => {
              setExpired([]);
              navigate("/closure");
            }}
          >
            Ir para o fechamento
          </button>
        </>
      }
    >
      <div style={dialogBody}>
        {expired.map((v, i) => (
          <div key={i}>
            <b>{v.name}</b>: {formatDateBr(v.start)} a {formatDateBr(v.end)}
          </div>
        ))}
        <br />O período terminou. Trate o ponto e faça o <b>fechamento</b> para iniciar o próximo
        período.
      </div>
    </Modal>
  );
}
