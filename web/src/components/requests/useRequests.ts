import { useCallback, useEffect, useState } from "react";
import { timesheetService } from "../../service/timesheet";
import { errorText } from "../../utils/format";
import type { RequestList, TimesheetOptions } from "../../utils/requests/rules";
import { listRequests } from "../../service/requests";

/** filtros e lista de solicitações (com as opções do tratamento) */
export function useRequests() {
  const [status, setStatus] = useState("PENDING");
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const [data, setData] = useState<RequestList | null>(null);
  const [opt, setOpt] = useState<TimesheetOptions>({});
  const [msg, setMsg] = useState("");
  const [photo, setPhoto] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      const [r, o] = await Promise.all([
        listRequests<RequestList>(status, search),
        timesheetService.options<TimesheetOptions>(),
      ]);
      setData(r);
      setOpt(o);
      setMsg("");
    } catch (e) {
      setMsg(errorText(e));
    }
  }, [status, search]);

  useEffect(() => {
    const t = setTimeout(load, 0);
    return () => clearTimeout(t);
  }, [load]);
  return { status, setStatus, q, setQ, search, setSearch, data, opt, msg, photo, setPhoto, load };
}
