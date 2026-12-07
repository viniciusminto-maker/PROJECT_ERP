/* ---------- menu da batida ---------- */
import { useEffect } from "react";
import { formatDateBr } from "../../utils/format";
import { punchMenuItems } from "../../utils/timesheet/grid";
import { PUNCH_ORIGIN } from "../../constants/timesheet";
import type { OnPunchAction, PunchMenuState } from "./types";

export function PunchMenu({
  menu,
  onClose,
  onAction,
}: {
  menu: PunchMenuState;
  onClose: () => void;
  onAction: OnPunchAction;
}) {
  const { punch: m, day } = menu;
  useEffect(() => {
    const k = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", k);
    return () => window.removeEventListener("keydown", k);
  }, [onClose]);
  const items = punchMenuItems(m);
  return (
    <div className="tr-menu-fundo" onMouseDown={onClose}>
      <div
        className="tr-menu"
        role="menu"
        style={{ left: menu.x, top: Math.min(menu.y, innerHeight - 220) }}
        onMouseDown={(e) => e.stopPropagation()}
      >
        <div className="cab">
          {formatDateBr(day)} · {m.type === "F" ? "F.M." : m.time} · {PUNCH_ORIGIN[m.type]}
        </div>
        {items.map(([a, ic, t]) => (
          <button
            key={a + t}
            role="menuitem"
            onClick={() => onAction(a, m, day)}
            autoFocus={a === items[0]?.[0]}
          >
            <i className={"ti " + ic} /> {t}
          </button>
        ))}
      </div>
    </div>
  );
}
