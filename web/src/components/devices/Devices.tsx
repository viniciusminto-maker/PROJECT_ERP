/*
 * Administração › Dispositivos: cada celular/tablet do ponto entra pelo QR (endereço do servidor + token do aparelho).
 * Aparelho com empresas recebe só os rostos delas. Desativar corta o aparelho na hora; reativar faz o mesmo QR valer.
 */
import { useCallback, useEffect, useState } from "react";
import QRCode from "qrcode";
import {
  devicesService,
  type Device,
  type DeviceCompany,
  type DeviceQr,
} from "../../service/devices";
import { useSession } from "../../hooks/useSession";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { Field } from "../common/Field";
import { formatDateTimeBr, errorText } from "../../utils/format";
import { Modal } from "../common/Modal";
import { useToast } from "../common/Toast";

export function Devices() {
  const { user } = useSession();
  const toast = useToast();
  const [list, setList] = useState<Device[]>([]);
  const [companies, setCompanies] = useState<DeviceCompany[]>([]);
  const [msg, setMsg] = useState("");
  const [isNew, setIsNew] = useState<{
    name: string;
    location: string;
    companyIds: number[];
  } | null>(null);
  const [qr, setQr] = useState<{ name: string; img: string; base: string } | null>(null);

  const load = useCallback(async () => {
    try {
      const r = await devicesService.list();
      setList(Array.isArray(r) ? r : []);
      setMsg("");
    } catch (e) {
      setMsg(errorText(e));
    }
  }, []);

  useEffect(() => {
    const t = setTimeout(load, 0);
    devicesService
      .companies()
      .then((r) => setCompanies(Array.isArray(r) ? r : []))
      .catch(() => {});
    return () => clearTimeout(t);
  }, [load]);

  async function showQr(name: string, q: DeviceQr) {
    setQr({
      name,
      base: q.base,
      img: await QRCode.toDataURL(JSON.stringify(q), { width: 280, errorCorrectionLevel: "M" }),
    });
  }

  async function create() {
    if (!isNew?.name.trim()) return setMsg("Dê um nome ao aparelho (ex.: Tablet recepção).");
    try {
      const r = await devicesService.create({
        name: isNew.name.trim(),
        location: isNew.location.trim(),
        companyIds: isNew.companyIds,
        tenant: user?.tenant,
      });
      setIsNew(null);
      load();
      showQr(r.name, r.qr);
    } catch (e) {
      setMsg(errorText(e));
    }
  }

  async function action(d: Device, type: "qr" | "deactivate" | "reactivate") {
    try {
      if (type === "qr") {
        const r = await devicesService.qr(d.id);
        return showQr(d.name, r.qr);
      }
      if (type === "deactivate") await devicesService.deactivate(d.id);
      else await devicesService.reactivate(d.id);
      toast(
        type === "deactivate"
          ? "Aparelho desativado."
          : "Aparelho reativado: o QR que ele já tem volta a valer.",
      );
      load();
    } catch (e) {
      toast(errorText(e), "erro");
    }
  }

  const companyName = (id: number) => {
    const e = companies.find((x) => x.id === id);
    return e ? e.tradeName || e.legalName || String(e.code) : String(id);
  };

  return (
    <>
      <PageHeader
        title="Dispositivos (QR)"
        text="Celulares e tablets do ponto. O app lê o QR para se conectar. Cadastrar, desativar e ver o QR pedem a permissão de gerir usuários."
      >
        <button
          className="btn pink"
          onClick={() => {
            setMsg("");
            setIsNew({ name: "", location: "", companyIds: [] });
          }}
        >
          <i className="ti ti-qrcode" /> Novo aparelho
        </button>
      </PageHeader>
      <Notice text={!isNew ? msg : ""} />
      <div className="panel-card">
        <h3>
          <i className="ti ti-device-mobile" /> Dispositivos (QR)
          <button
            type="button"
            className="h3-action"
            style={{ border: 0, background: "none", font: "inherit", padding: 0 }}
            onClick={load}
          >
            ↻ Atualizar
          </button>
        </h3>
        {list.length ? (
          <div className="rolagem">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Nome</th>
                  <th>Empresas</th>
                  <th>Criado</th>
                  <th>Último uso</th>
                  <th>Status</th>
                  <th>Ações</th>
                </tr>
              </thead>
              <tbody>
                {list.map((d) => (
                  <tr key={d.id}>
                    <td>
                      <div style={{ fontWeight: 600 }}>{d.name}</div>
                      {d.location ? (
                        <div style={{ fontSize: 11, color: "var(--text-muted-fg)" }}>{d.location}</div>
                      ) : null}
                    </td>
                    <td>
                      {d.companyIds?.length ? (
                        d.companyIds.map((id) => (
                          <span key={id} className="chip" style={{ marginRight: 4 }}>
                            {companyName(id)}
                          </span>
                        ))
                      ) : (
                        <span className="chip azul">Todas</span>
                      )}
                    </td>
                    <td style={{ color: "var(--text-muted-fg)", fontSize: 12 }}>
                      {formatDateTimeBr(d.createdAt)}
                    </td>
                    <td style={{ color: "var(--text-muted-fg)", fontSize: 12 }}>
                      {formatDateTimeBr(d.lastUsedAt) || "nunca"}
                    </td>
                    <td>
                      <span className={"badge " + (d.active ? "with" : "old")}>
                        {d.active ? "ativo" : "desativado"}
                      </span>
                    </td>
                    <td>
                      <div style={{ display: "flex", gap: 6 }}>
                        {d.active ? (
                          <>
                            <button
                              className="btn-edit-row"
                              title="Ver QR"
                              aria-label="Ver QR"
                              onClick={() => action(d, "qr")}
                            >
                              <i className="ti ti-qrcode" />
                            </button>
                            <button
                              className="btn-edit-row"
                              title="Desativar"
                              aria-label="Desativar"
                              onClick={() => action(d, "deactivate")}
                            >
                              <i className="ti ti-trash" />
                            </button>
                          </>
                        ) : (
                          <button
                            className="btn sm"
                            style={{ background: "#16a34a", borderColor: "#16a34a", color: "#fff" }}
                            title="O QR que o aparelho já tem volta a valer"
                            onClick={() => action(d, "reactivate")}
                          >
                            <i className="ti ti-device-mobile-check" /> Reativar
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="empty-state">Nenhum aparelho cadastrado.</div>
        )}
      </div>

      <Modal
        title="Novo aparelho"
        isOpen={!!isNew}
        onClose={() => setIsNew(null)}
        footer={
          <>
            <button className="btn ghost" onClick={() => setIsNew(null)}>
              Cancelar
            </button>
            <button className="btn pink" onClick={create}>
              <i className="ti ti-qrcode" /> Cadastrar e mostrar o QR
            </button>
          </>
        }
      >
        {isNew ? (
          <>
            <div className="fgrid">
              <Field label="Nome">
                <input
                  value={isNew.name}
                  onChange={(e) => setIsNew({ ...isNew, name: e.target.value })}
                  placeholder="ex.: Tablet recepção"
                  autoFocus
                />
              </Field>
              <Field label="Local (opcional)">
                <input
                  value={isNew.location}
                  onChange={(e) => setIsNew({ ...isNew, location: e.target.value })}
                  placeholder="Portaria principal"
                />
              </Field>
            </div>
            <div className="adm-emps" style={{ marginTop: 10 }}>
              <small>
                Empresas cujos rostos o aparelho recebe (nenhuma marcada = <b>todas</b>):
              </small>
              <div className="adm-chks">
                {companies.map((e) => (
                  <label key={e.id}>
                    <input
                      type="checkbox"
                      checked={isNew.companyIds.includes(e.id)}
                      onChange={(ev) =>
                        setIsNew({
                          ...isNew,
                          companyIds: ev.target.checked
                            ? [...isNew.companyIds, e.id]
                            : isNew.companyIds.filter((x) => x !== e.id),
                        })
                      }
                    />
                    {e.code} – {e.tradeName || e.legalName}
                  </label>
                ))}
                {!companies.length ? <i>Base sem empresas.</i> : null}
              </div>
            </div>
            <Notice text={msg} />
          </>
        ) : null}
      </Modal>

      <Modal
        title={`QR do aparelho: ${qr?.name ?? ""}`}
        isOpen={!!qr}
        onClose={() => setQr(null)}
        width={420}
        footer={
          <button className="btn ghost" onClick={() => setQr(null)}>
            Fechar
          </button>
        }
      >
        {qr ? (
          <div style={{ textAlign: "center" }}>
            <div
              style={{
                background: "#181f2d",
                padding: 14,
                borderRadius: 12,
                display: "inline-block",
                border: "1px solid #2b3346",
              }}
            >
              <img
                src={qr.img}
                alt="QR do aparelho"
                width={260}
                height={260}
                style={{ display: "block" }}
              />
            </div>
            <p style={{ margin: "14px 0", fontSize: 12.5, color: "#9ca7b8" }}>
              No app PROJECT_ERP Ponto, toque em “Ler o QR do aparelho”. Servidor: {qr.base}
            </p>
            <Notice
              type="info"
              text="O QR contém o token do aparelho: não envie por mensagem nem deixe exposto."
            />
          </div>
        ) : null}
      </Modal>
    </>
  );
}
