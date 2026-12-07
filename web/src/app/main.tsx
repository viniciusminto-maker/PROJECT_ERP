/* entrada do painel: estilos, sessão, toasts e as rotas */
import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { RouterProvider } from "react-router";
import "@tabler/icons-webfont/dist/tabler-icons.min.css";
import "../assets/styles/index.css";
import { router } from "./routes";
import { SessionProvider } from "../hooks/useSession";
import { ToastProvider } from "../components/common/Toast";
/* visual do painel atual, sem mudanças, por ÚLTIMO (depois do CSS de cada tela), com o tema-projecterp.css no fim */
import "../assets/styles/legacy/01-registrations.css";
import "../assets/styles/legacy/02-timesheet.css";
import "../assets/styles/legacy/03-reports.css";
import "../assets/styles/legacy/04-index.css";
import "../assets/styles/legacy/05-projecterp-theme.css";
import "../assets/styles/legacy/06-dark.css";

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <SessionProvider>
      <ToastProvider>
        <RouterProvider router={router} />
      </ToastProvider>
    </SessionProvider>
  </StrictMode>,
);
