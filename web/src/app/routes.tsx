/* tabela de rotas do painel (endereços /#/... em inglês desde PE-15) */
import { createHashRouter, Outlet, useRouteError } from "react-router";
import { Layout } from "./Layout";
import { useSession } from "../hooks/useSession";
import { Calendars, Justifications } from "../components/registrations/Calendars";
import { Companies } from "../components/registrations/Companies";
import { Schedules } from "../components/registrations/Schedules";
import { Rosters, Events, ClassHours } from "../components/registrations/Others";
import { Parameters } from "../components/registrations/Parameters";
import { Account } from "../components/account/Account";
import { Payroll } from "../components/routines/Payroll";
import { ImportAfd } from "../components/routines/ImportAfd";
import { Cleanup } from "../components/routines/Cleanup";
import { Recalculation } from "../components/routines/Recalculation";
import { Collective } from "../components/routines/Collective";
import { Daily } from "../components/routines/Daily";
import { AllowanceSchedule } from "../components/routines/AllowanceSchedule";
import { Maintenance } from "../components/routines/Maintenance";
import { GenerateFaces } from "../components/routines/GenerateFaces";
import { Dashboard } from "../components/dashboards/Dashboard";
import { Nr1, Nr1Keys } from "../components/dashboards/Nr1";
import { ChangeLog, SystemLog } from "../components/logs/Logs";
import { Tenants } from "../components/tenants/Tenants";
import { Spreadsheets } from "../components/spreadsheets/Spreadsheets";
import { Locations } from "../components/locations/Locations";
import { ClockIn } from "../components/clocking/ClockIn";
import { Devices } from "../components/devices/Devices";
import { DocSearch, DocDetail, DocList, DocDashboard } from "../components/documents/Documents";
import { Publish } from "../components/documents/Publish";
import { Materials, Profiles } from "../components/ppe/Registrations";
import { Deliver } from "../components/ppe/Deliver";
import { Stock } from "../components/ppe/Stock";
import { PpeConfig, Movements, PpeDashboard } from "../components/ppe/Others";
import { Closure } from "../components/closure/Closure";
import { FiscalRoute } from "../components/fiscal/Fiscal";
import { Home } from "../components/home/Home";
import { Login } from "../components/login/Login";
import { Persons } from "../components/persons/Persons";
import { ReportRoute } from "../components/reports/Reports";
import { PersonRoute } from "../components/persons/Person";
import { Requests } from "../components/requests/Requests";
import { Timesheet } from "../components/timesheet/Timesheet";
import { Users } from "../components/users/Users";

/* rotas por "#" (/#/persons): a API Java serve só o index.html, sem precisar conhecer as rotas */
export const router = createHashRouter([
  {
    element: <Gate />,
    children: [
      {
        element: <Layout />,
        errorElement: <ScreenError />,
        children: [
          { index: true, element: <Home /> },
          { path: "solicitations", element: <Requests /> },
          { path: "timesheet", element: <Timesheet /> },
          { path: "timesheet/collective", element: <Collective /> },
          { path: "routines/daily", element: <Daily /> },
          { path: "routines/allowance-schedules", element: <AllowanceSchedule /> },
          { path: "routines/recalculation", element: <Recalculation /> },
          { path: "routines/import-afd", element: <ImportAfd /> },
          { path: "routines/cleanup", element: <Cleanup /> },
          { path: "routines/payroll", element: <Payroll /> },
          { path: "routines/maintenance", element: <Maintenance /> },
          { path: "routines/generate-faces", element: <GenerateFaces /> },
          { path: "dashboards/management", element: <Dashboard key="g" type="gerencial" /> },
          { path: "dashboards/absenteeism", element: <Dashboard key="a" type="absenteismo" /> },
          { path: "dashboards/nr1", element: <Nr1 /> },
          { path: "nr1/keys", element: <Nr1Keys /> },
          { path: "log/changes", element: <ChangeLog /> },
          { path: "log/system", element: <SystemLog /> },
          { path: "tenants", element: <Tenants /> },
          { path: "spreadsheets", element: <Spreadsheets /> },
          { path: "reports/locations", element: <Locations /> },
          { path: "clock-in", element: <ClockIn /> },
          { path: "closure", element: <Closure /> },
          { path: "reports/:tipo", element: <ReportRoute /> },
          { path: "reports", element: <ReportRoute /> },
          { path: "fiscal/:tipo", element: <FiscalRoute /> },
          { path: "fiscal", element: <FiscalRoute /> },
          { path: "documents", element: <DocDashboard /> },
          { path: "documents/list", element: <DocList /> },
          { path: "documents/search", element: <DocSearch /> },
          { path: "documents/publish", element: <Publish /> },
          { path: "documents/:id", element: <DocDetail /> },
          { path: "ppe", element: <PpeDashboard /> },
          { path: "ppe/dashboard", element: <PpeDashboard /> },
          { path: "ppe/deliver", element: <Deliver /> },
          { path: "ppe/materials", element: <Materials /> },
          { path: "ppe/profiles", element: <Profiles /> },
          { path: "ppe/stock", element: <Stock /> },
          { path: "ppe/movements", element: <Movements /> },
          { path: "ppe/config", element: <PpeConfig /> },
          { path: "persons", element: <Persons /> },
          { path: "registrations/companies", element: <Companies /> },
          { path: "registrations/schedules", element: <Schedules /> },
          { path: "registrations/rosters", element: <Rosters /> },
          { path: "registrations/class-hours", element: <ClassHours /> },
          { path: "registrations/events", element: <Events /> },
          { path: "registrations/calendars", element: <Calendars /> },
          { path: "registrations/parameters", element: <Parameters /> },
          { path: "registrations/justifications", element: <Justifications /> },
          { path: "persons/new", element: <PersonRoute /> },
          { path: "persons/:pk", element: <PersonRoute /> },
          { path: "users", element: <Users /> },
          { path: "devices", element: <Devices /> },
          { path: "account", element: <Account /> },
          { path: "*", element: <div className="empty-state">Tela não encontrada.</div> },
        ],
      },
    ],
  },
]);

/** erro inesperado numa tela: mostra o motivo e um caminho de volta (em vez da página de erro do roteador) */
function ScreenError() {
  const e = useRouteError();
  return (
    <div className="login-screen" style={{ display: "flex" }}>
      <div className="login-card">
        <h3 style={{ margin: "0 0 8px", fontSize: 16 }}>Algo deu errado nesta tela</h3>
        <p style={{ margin: "0 0 18px", color: "var(--text-muted-fg)", fontSize: 13.5 }}>
          {e instanceof Error ? e.message : String(e)}
        </p>
        <div style={{ display: "flex", gap: 8 }}>
          <button className="btn primary" onClick={() => location.reload()}>
            Recarregar
          </button>
          <a className="btn ghost" href="#/" style={{ textDecoration: "none" }}>
            Ir para o início
          </a>
        </div>
      </div>
    </div>
  );
}

/** sem sessão = login; senha vencida ou provisória = só a troca de senha */
function Gate() {
  const { user, loading } = useSession();
  if (loading) return <div className="carregando">Carregando…</div>;
  if (!user) return <Login />;
  if (user.passwordExpired) return <Account mandatory />;
  if (user.mfaPending) return <Account mfaRequired />;
  return <Outlet />;
}
