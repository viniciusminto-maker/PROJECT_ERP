import type { CSSProperties, ReactNode } from "react";
import type { Company, HourBank, Skip } from "../../model/closure";

export type {
  Company,
  ClosureCompanies,
  ClosureHistory,
  HistoryItem,
  HourBank,
  Job,
  Period,
  Publish,
} from "../../model/closure";

export type ClosureTab = "open" | "history";

export type Dialog =
  | { t: "close"; e: Company; hourBank: HourBank | null }
  | { t: "batch"; list: Company[]; hourBanks: Array<HourBank | null> }
  | { t: "period"; e: Company }
  | { t: "hourBank"; e: Company; hourBank: HourBank }
  | { t: "undo"; e: Company };

export interface AlertMsg {
  title: string;
  text: ReactNode;
}
export interface SkipPrompt extends Skip {
  text: string;
  action: string;
  retry: () => Promise<void>;
}

/** corpo das janelas do fechamento */
export const dialogBody: CSSProperties = { fontSize: 13.5, color: "var(--text-fg)", lineHeight: 1.5 };
