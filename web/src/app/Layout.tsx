/*
 * Estrutura do painel com a MESMA cara do painel atual (src/index.html + src/css/tema-projecterp.css): barra azul-marinho
 * com os grupos em pílulas (o ativo em verde-água), "Registrar ponto" e o usuário à direita; moldura branca arredondada;
 * menu lateral em cartão com o título do grupo, os ícones Tabler e a seta que recolhe (só ícones). Até 1024 px a barra
 * de cima fica só com ícones e a lateral só com ícones (a seta a abre por cima), como no painel atual.
 */
import { useEffect, useRef, useState } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router";
import { useSession } from "../hooks/useSession";
import { OverduePeriodNotice } from "../components/closure/Closure";
import { Maya } from "../components/ai/Maya";
import { PendingRequestsContext, usePendingRequestsSource } from "../hooks/usePendingRequests";

interface MenuItem {
  to: string;
  label: string;
  icon: string; // nome do ícone Tabler sem o "ti-"
  count?: number;
  so?: "gerir" | "master";
}
interface MenuGroup {
  name: string;
  icon: string;
  items: MenuItem[];
}

export function Layout() {
  const { user, signOut, switchTenant } = useSession();
  const pendingRequests = usePendingRequestsSource();
  const currentLocation = useLocation();
  const navigate = useNavigate();
  const sidebar = useRef<HTMLElement>(null);
  // celular/tablet (até 1024 px): a barra lateral fica só com os ícones e a seta a abre por cima (como o painel atual)
  const [isMobile, setIsMobile] = useState(() => window.matchMedia("(max-width:1024px)").matches);
  const [mini, setMini] = useState(() => {
    try {
      return localStorage.getItem("menuMini") === "1";
    } catch {
      return false; // sem armazenamento: só não lembra
    }
  });
  const [mobileOpen, setMobileOpen] = useState(false);

  useEffect(() => {
    const mq = window.matchMedia("(max-width:1024px)");
    const changed = () => {
      setIsMobile(mq.matches);
      setMobileOpen(false);
    };
    mq.addEventListener("change", changed);
    return () => mq.removeEventListener("change", changed);
  }, []);
  // as classes ficam no <body>, como no painel atual (o tema usa body.menu-mini e body.menu-aberto)
  useEffect(() => {
    document.body.classList.toggle("menu-mini", mini);
    try {
      localStorage.setItem("menuMini", mini ? "1" : "0");
    } catch {
      /* sem armazenamento: só não lembra */
    }
  }, [mini]);
  useEffect(() => {
    document.body.classList.toggle("menu-aberto", mobileOpen);
  }, [mobileOpen]);
  useEffect(() => () => document.body.classList.remove("menu-mini", "menu-aberto"), []);
  // celular: escolher uma tela ou tocar fora da barra fecha
  useEffect(() => {
    const t = setTimeout(() => setMobileOpen(false), 0);
    return () => clearTimeout(t);
  }, [currentLocation.pathname]);
  useEffect(() => {
    if (!mobileOpen) return;
    const outside = (e: MouseEvent) => {
      if (sidebar.current && !sidebar.current.contains(e.target as Node)) setMobileOpen(false);
    };
    document.addEventListener("click", outside);
    return () => document.removeEventListener("click", outside);
  }, [mobileOpen]);

  if (!user) return null;
  // mesmos grupos, nomes, ordem e ícones do painel atual
  const groups: MenuGroup[] = [
    {
      name: "Dashboards",
      icon: "layout-dashboard",
      items: [
        { to: "/", label: "Início", icon: "home" },
        { to: "/dashboards/management", label: "Painel gerencial", icon: "chart-bar" },
        { to: "/dashboards/absenteeism", label: "Absenteísmo", icon: "user-off" },
        { to: "/dashboards/nr1", label: "Risco NR-1 (psicossocial)", icon: "mood-heart" },
      ],
    },
    {
      name: "Cadastros",
      icon: "users",
      items: [
        { to: "/persons", label: "Pessoas", icon: "user" },
        { to: "/registrations/companies", label: "Empresas", icon: "building" },
        { to: "/registrations/schedules", label: "Horários", icon: "clock" },
        { to: "/registrations/rosters", label: "Escalas", icon: "repeat" },
        { to: "/registrations/class-hours", label: "Hora-aula", icon: "school" },
        { to: "/registrations/events", label: "Eventos", icon: "tag" },
        { to: "/registrations/calendars", label: "Calendários / feriados", icon: "calendar-star" },
        { to: "/registrations/parameters", label: "Parâmetros e Hora Extra", icon: "adjustments" },
        { to: "/registrations/justifications", label: "Justificativas", icon: "file-check" },
      ],
    },
    {
      name: "Rotinas",
      icon: "clock-edit",
      items: [
        { to: "/timesheet", label: "Tratamento de Ponto", icon: "clock-edit" },
        { to: "/timesheet/collective", label: "Tratamento coletivo", icon: "users-group" },
        {
          to: "/solicitations",
          label: "Solicitações do app",
          icon: "inbox",
          count: pendingRequests.pending ?? 0,
        },
        { to: "/routines/daily", label: "Ponto diário", icon: "calendar-time" },
        {
          to: "/routines/allowance-schedules",
          label: "Programação de abonos",
          icon: "calendar-check",
        },
        { to: "/closure", label: "Fechamento de período", icon: "lock" },
        { to: "/routines/recalculation", label: "Recálculo", icon: "refresh" },
        { to: "/routines/import-afd", label: "Importar AFD", icon: "file-import" },
        { to: "/routines/cleanup", label: "Limpeza de dias", icon: "eraser", so: "master" },
        { to: "/routines/payroll", label: "Exportar para a folha", icon: "file-export" },
        { to: "/routines/maintenance", label: "Manutenção geral", icon: "users-group" },
        {
          to: "/routines/generate-faces",
          label: "Gerar faces para o app",
          icon: "face-id",
          so: "gerir",
        },
      ],
    },
    {
      name: "Relatórios",
      icon: "report",
      items: [
        { to: "/reports/time-card", label: "Espelho de ponto", icon: "file-text" },
        { to: "/reports/closure", label: "Fechamento", icon: "file-invoice" },
        { to: "/reports/occurrences", label: "Ocorrências", icon: "alert-triangle" },
        { to: "/reports/hour-bank", label: "Banco de horas", icon: "building-bank" },
        { to: "/reports/totals", label: "Totalizador acumulado", icon: "sum" },
        { to: "/reports/locations", label: "Locais de registro", icon: "map-pin" },
      ],
    },
    {
      name: "Publicações",
      icon: "file-certificate",
      items: [
        { to: "/documents", label: "Documentos", icon: "files" },
        { to: "/documents/search", label: "Buscar e baixar", icon: "file-search" },
      ],
    },
    {
      name: "Fiscais",
      icon: "file-certificate",
      items: [
        { to: "/fiscal/afd", label: "AFD", icon: "fingerprint" },
        { to: "/fiscal/aej", label: "AEJ", icon: "file-certificate" },
      ],
    },
    {
      name: "Materiais e EPIs",
      icon: "helmet",
      items: [
        { to: "/ppe/dashboard", label: "Painel", icon: "layout-dashboard" },
        { to: "/ppe/deliver", label: "Entregar e devolver", icon: "package-export" },
        { to: "/ppe/materials", label: "Materiais e CAs", icon: "helmet" },
        { to: "/ppe/profiles", label: "Perfis por cargo", icon: "briefcase" },
        { to: "/ppe/stock", label: "Estoque", icon: "building-warehouse" },
        { to: "/ppe/movements", label: "Movimentos e termos", icon: "file-type-pdf" },
        { to: "/ppe/config", label: "Configurações", icon: "settings" },
      ],
    },
    {
      name: "Configurações",
      icon: "settings",
      items: [
        { to: "/users", label: "Usuários", icon: "users", so: "gerir" },
        { to: "/devices", label: "Dispositivos (QR)", icon: "device-mobile", so: "gerir" },
        { to: "/tenants", label: "Bases de clientes", icon: "database", so: "master" },
        { to: "/nr1/keys", label: "NR-1 (por base e empresa)", icon: "mood-heart", so: "master" },
        { to: "/log/changes", label: "Log de alterações", icon: "history" },
        { to: "/log/system", label: "Log do sistema", icon: "list-search" },
        { to: "/spreadsheets", label: "Planilhas (importar/exportar)", icon: "file-spreadsheet" },
        { to: "/account", label: "Minha conta", icon: "user-circle" },
      ],
    },
  ];
  const can = (i: MenuItem) => !i.so || (i.so === "master" ? user.master : user.manageUsers);
  const visible = groups
    .map((g) => ({ ...g, itens: g.items.filter(can) }))
    .filter((g) => g.itens.length);
  // grupo da tela aberta: o item com o caminho mais longo que bate com a rota
  const path = currentLocation.pathname;
  let currentGroup = visible[0]?.name ?? "";
  let best = -1;
  for (const g of visible)
    for (const i of g.itens) {
      const matches = i.to === "/" ? path === "/" : path === i.to || path.startsWith(i.to + "/");
      if (matches && i.to.length > best) {
        best = i.to.length;
        currentGroup = g.name;
      }
    }
  if (path.startsWith("/persons")) currentGroup = "Cadastros";
  const inSidebar = visible.filter((g) => g.name === currentGroup);
  const initial = (user.username || "?").trim()[0]?.toUpperCase() ?? "?";
  const arrowOpen = isMobile ? mobileOpen : !mini;

  return (
    <div className="app">
      <header className="app-header">
        <NavLink to="/" className="app-logo">
          <div className="lg-icon logo-img">
            <img src="./logo.svg" alt="PROJECT_ERP" />
          </div>
          <span id="brand-nome">PROJECT_ERP</span>
        </NavLink>
        <nav className="app-nav" aria-label="Grupos do menu">
          {visible.map((g) => (
            <button
              key={g.name}
              type="button"
              title={g.name}
              className={g.name === currentGroup ? "active" : ""}
              onClick={() => g.itens[0] && navigate(g.itens[0].to)}
            >
              <i className={"ti ti-" + g.icon} /> {g.name}
            </button>
          ))}
          <NavLink
            to="/clock-in"
            className={({ isActive }) => "nav-registrar" + (isActive ? " active" : "")}
            title="Registrar ponto pelo reconhecimento facial"
          >
            <i className="ti ti-clock-check" /> Registrar ponto
          </NavLink>
          <button
            type="button"
            className="nav-maya"
            title="Fale com a Maya, a assistente de IA"
            onClick={() => window.dispatchEvent(new Event("maya:alternar"))}
          >
            <i className="ti ti-sparkles" /> Maya (IA)
          </button>
        </nav>
        <div className="app-direita">
          {user.master && user.tenants?.length ? (
            <select
              className="app-base"
              aria-label="Base"
              value={user.tenant}
              onChange={(e) => switchTenant(e.target.value)}
            >
              {user.tenants.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.label}
                </option>
              ))}
            </select>
          ) : (
            <span className="app-empresa">{user.companyName}</span>
          )}
          <NavLink to="/account" className="app-user" title="Minha conta: trocar senha">
            <div className="av">{initial}</div>
            <span id="user-name">{user.username}</span>
            <i className="ti ti-chevron-down" style={{ fontSize: 14, opacity: 0.7 }} />
          </NavLink>
          <button
            className="app-sair"
            type="button"
            title="Sair"
            aria-label="Sair"
            onClick={signOut}
          >
            <i className="ti ti-logout" />
          </button>
        </div>
      </header>
      <div className="app-body">
        <aside className="sidebar" aria-label="Menu" ref={sidebar}>
          <button
            type="button"
            className="side-toggle"
            title={arrowOpen ? "Recolher menu" : "Expandir menu"}
            aria-label={arrowOpen ? "Recolher menu" : "Expandir menu"}
            onClick={(e) => {
              e.stopPropagation();
              if (isMobile) setMobileOpen(!mobileOpen);
              else setMini(!mini);
            }}
          >
            <i className={"ti ti-chevron-" + (arrowOpen ? "left" : "right")} />
          </button>
          {inSidebar.map((g) => (
            <div key={g.name} className="side-group">
              <h4>{g.name}</h4>
              {g.itens.map((i) => (
                <NavLink
                  key={i.to}
                  to={i.to}
                  end={i.to === "/" || i.to === "/timesheet" || i.to === "/documents"}
                  className={({ isActive }) => (isActive ? "active" : "")}
                  title={i.label}
                >
                  <i className={"ti ti-" + i.icon} /> {i.label}
                  {i.count ? <span className="contador">{i.count}</span> : null}
                </NavLink>
              ))}
            </div>
          ))}
        </aside>
        <main className="main-content">
          <section className="view active">
            <PendingRequestsContext value={pendingRequests}>
              <Outlet />
            </PendingRequestsContext>
          </section>
          <OverduePeriodNotice />
          <Maya />
        </main>
      </div>
    </div>
  );
}
