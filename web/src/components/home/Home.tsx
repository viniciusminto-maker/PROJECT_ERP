/* Início: resumo do que pede atenção (pedidos do app, rostos faltando, aparelhos) com atalhos */
import { useEffect, useState } from "react";
import { Link } from "react-router";
import { personsService } from "../../service/persons";
import { devicesService } from "../../service/devices";
import { useSession } from "../../hooks/useSession";
import { PageHeader } from "../common/PageHeader";
import { FRESH_MS, usePendingRequests } from "../../hooks/usePendingRequests";

interface Summary {
  active?: number;
  withoutFace?: number;
  devices?: number;
}

export function Home() {
  const { user } = useSession();
  const [r, setR] = useState<Summary>({});
  const { pending, refreshIfStale } = usePendingRequests();

  // pendentes: número compartilhado com o menu, relido ao abrir o Início (reaproveita a leitura recente do menu)
  useEffect(() => {
    void refreshIfStale(FRESH_MS);
  }, [refreshIfStale]);

  useEffect(() => {
    const total = (query: Record<string, string | number>) =>
      personsService
        .list<{ total?: number }>(query)
        .then((x) => Number(x.total) || 0)
        .catch(() => undefined);
    Promise.all([
      total({ status: "active", pageSize: 1 }),
      total({ status: "active", face: "without", pageSize: 1 }),
      user?.manageUsers
        ? devicesService
            .list()
            .then((x) => (Array.isArray(x) ? x : []).filter((d) => d.active).length)
            .catch(() => undefined)
        : Promise.resolve(undefined),
    ]).then(([onlyActive, noFace, devices]) =>
      setR({ active: onlyActive, withoutFace: noFace, devices }),
    );
  }, [user?.manageUsers]);

  const card = (
    title: string,
    value: number | undefined,
    to: string,
    hint: string,
    alertMsg = false,
  ) => (
    // mesmo cartão de KPI dos dashboards do painel atual (db-kpi: borda colorida à esquerda, título, valor e legenda)
    <Link
      to={to}
      className="db-kpi"
      style={{
        ["--c" as string]: alertMsg && value ? "#f59e0b" : "#1fc3a4",
        textDecoration: "none",
        color: "inherit",
        display: "block",
      }}
    >
      <div className="t">{title}</div>
      <div className="v">{value ?? "—"}</div>
      <div className="s">{hint}</div>
    </Link>
  );

  return (
    <>
      <PageHeader
        title={`Olá, ${user?.username ?? ""}`}
        text={`${user?.companyName ?? ""} · painel novo em migração: o que ainda não está aqui abre no painel atual, pelo menu.`}
      />
      <div className="db-kpis">
        {card(
          "Pedidos do app aguardando",
          pending,
          "/solicitations",
          "Marcações, abonos e atestados",
          true,
        )}
        {card("Colaboradores ativos", r.active, "/persons", "Cadastro de pessoas")}
        {card(
          "Ativos sem rosto cadastrado",
          r.withoutFace,
          "/persons",
          "Não batem ponto pelo rosto",
          true,
        )}
        {user?.manageUsers
          ? card("Aparelhos ativos", r.devices, "/devices", "Celulares e tablets do ponto")
          : null}
      </div>
    </>
  );
}
