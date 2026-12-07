/*
 * Configurações › Bases de clientes (só o master). Mesmas rotas do painel atual (src/js/admin.js, abrirBases):
 * /api/admin/tenants (+ /count, /jobs/{id}, /cancellations, /activations, /{id}/cancel, /{id}/activate, /{id}/companies)
 * e /api/admin/import (origens, :base/padroes, cadastro). Na porta normal a API responde 404 com soAdministracao:
 * a tela então só explica que bases ficam no endereço de administração (rede privada).
 */
import { useEffect, useState } from "react";
import { ApiError } from "../../service/api";
import { tenantsService } from "../../service/tenants";
import { useSession } from "../../hooks/useSession";
import { Notice } from "../common/Notice";
import { PageHeader } from "../common/PageHeader";
import { QuestionDialog } from "../timesheet/Dialogs";
import { countText } from "../../utils/tenants/format";
import { useTenantsScreen } from "./useTenantsScreen";
import { NewTenant } from "./NewTenant";
import { ImportSaturno } from "./ImportSaturno";
import { BasesTable } from "./BasesTable";
import { Trash } from "./Trash";
import { CancelTenant } from "./CancelTenant";
import { ActivateTenant } from "./ActivateTenant";
import { NewUser } from "./NewUser";

// endereço de administração (bases): vem do config.js do ambiente (ADMIN_URL); a API não o entrega (revisão N1)
const ADMIN_URL = String(
  (window as unknown as { APP_CONFIG?: { ADMIN_URL?: string } }).APP_CONFIG?.ADMIN_URL ?? "",
).replace(/\/+$/, "");

export function Tenants() {
  const { user } = useSession();
  const [adminOnly, setAdminOnly] = useState<boolean | null>(null);
  useEffect(() => {
    if (!user?.master) return;
    tenantsService
      .list()

      .then(() => setAdminOnly(false))
      .catch((e: unknown) =>
        setAdminOnly(e instanceof ApiError && e.status === 404 && e.code === "NOT_FOUND"),
      );
  }, [user?.master]);
  if (!user?.master)
    return (
      <>
        <PageHeader title="Bases de clientes" />
        <Notice text="Somente o usuário master gerencia bases." />
      </>
    );
  if (adminOnly === null)
    return (
      <>
        <PageHeader title="Bases de clientes" />
        <div className="empty-state">Carregando…</div>
      </>
    );
  if (adminOnly)
    return (
      <>
        <PageHeader
          title="Bases de clientes"
          text="Criação de bases e de banco, cancelamento e importação do Saturno ficam num endereço separado, só de administração."
        />
        <div className="panel-card">
          <div className="aviso info">
            <i className="ti ti-shield-lock" />
            <span>
              Abra pelo endereço de administração, que só funciona num computador conectado à rede
              privada (Tailscale) da Acme, e entre com o seu login de master.
            </span>
          </div>
          {ADMIN_URL ? (
            <div
              style={{
                marginTop: 12,
                display: "flex",
                gap: 10,
                alignItems: "center",
                flexWrap: "wrap",
              }}
            >
              <a
                className="btn pink"
                href={ADMIN_URL + "/#/tenants"}
                target="_blank"
                rel="noopener noreferrer"
              >
                <i className="ti ti-external-link" /> Abrir a administração de bases
              </a>
              <code style={{ fontSize: 12.5 }}>{ADMIN_URL}</code>
            </div>
          ) : null}
        </div>
      </>
    );
  return <TenantsScreen tenant={user.tenant} />;
}

function TenantsScreen({ tenant }: { tenant: string }) {
  const {
    list,
    error,
    canceled,
    question,
    setQuestion,
    canceling,
    setCanceling,
    activating,
    setActivating,
    newUser,
    setNewUser,
    fetchList,
    signIn,
    counts,
  } = useTenantsScreen();
  return (
    <>
      <PageHeader
        title="Bases de clientes"
        text="Cada cliente tem um schema próprio no PostgreSQL, com a estrutura e as rotinas completas. A base nova pode vir com dados de exemplo, só a configuração, ou com tudo importado de um banco do Saturno. Somente o usuário master acessa esta tela."
      />
      <NewTenant
        onCreatedItem={fetchList}
        onSignIn={signIn}
        onUser={(b) => setNewUser(b)}
        setQuestion={setQuestion}
      />
      <ImportSaturno bases={list?.bases ?? []} tenant={tenant} setQuestion={setQuestion} />
      <div className="panel-card">
        <h3>
          <i className="ti ti-database" /> Bases existentes{" "}
          <span
            className="h3-action"
            role="button"
            tabIndex={0}
            onClick={() => void fetchList()}
            onKeyDown={(e) => {
              if (e.key === "Enter" || e.key === " ") void fetchList();
            }}
          >
            ↻ Atualizar
          </span>
        </h3>
        {error ? (
          <Notice type="warn" text={error} />
        ) : !list ? (
          <div className="empty-state">Carregando…</div>
        ) : (
          <>
            <div className="adm-monitor">
              <div>
                <b>{countText(list.total)}</b>
                <small>funcionários ativos (todas as bases)</small>
              </div>
              <div>
                <b>{countText(list.bases.length)}</b>
                <small>bases</small>
              </div>
              <div>
                <b>{countText(counts.reduce((s, x) => s + (x.users ?? 0), 0))}</b>
                <small>usuários ativos</small>
              </div>
              <div>
                <b>{countText(counts.reduce((s, x) => s + (x.devices ?? 0), 0))}</b>
                <small>aparelhos ativos</small>
              </div>
            </div>
            <BasesTable
              list={list}
              tenant={tenant}
              onNewUser={setNewUser}
              onSignIn={signIn}
              onCancel={setCanceling}
            />
            <Trash c={canceled.c} a={canceled.a} onActivate={setActivating} />
          </>
        )}
      </div>
      <QuestionDialog p={question} onClose={() => setQuestion(null)} />
      {canceling ? (
        <CancelTenant
          b={canceling}
          onClose={(ok) => {
            setCanceling(null);
            if (ok) void fetchList();
          }}
        />
      ) : null}
      {activating ? (
        <ActivateTenant
          x={activating}
          onClose={(ok) => {
            setActivating(null);
            if (ok) void fetchList();
          }}
        />
      ) : null}
      {newUser ? (
        <NewUser
          b={newUser}
          onClose={(ok) => {
            setNewUser(null);
            if (ok) void fetchList();
          }}
        />
      ) : null}
    </>
  );
}
