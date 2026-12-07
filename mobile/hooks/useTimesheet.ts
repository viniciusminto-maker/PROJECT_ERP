/* State, loading and actions of MY TIMESHEET (period, requests to HR, PDF). */
import { DAY_MS } from '@/constants/time';
import { usePdfLoader } from '@/hooks/usePdfLoader';
import { toBrDate } from '@/utils/dates';
import { errorMessage } from '@/utils/errors';
import { useCallback, useState } from 'react';
import {
  cancelHrRequest,
  fetchHrRequests,
  fetchTimesheet,
  fetchTimesheetPdf,
} from '@/api/timesheet';
import { RequestError } from '@/api/request';
import { saveMeta, readMeta } from '@/storage/database';
import { MetaKey, type CachedValue } from '@/storage/keys';
import { useApp } from '@/context/AppContext';
import { openSheet, CLOSE_BUTTON } from '@/components/Sheet';
import { useSubtitle } from '@/hooks/useSubtitle';
import { toast } from '@/components/Toast';
import { recentRequests, type HrRequest, type TimesheetData } from '@/utils/timesheet';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

/** decided requests stay listed for this many days */
const DECIDED_REQUEST_VISIBLE_DAYS = 15;

export function useTimesheet() {
  const { api, employee } = useApp();
  const pk = employee?.employment.pk ?? '';
  useSubtitle(
    employee ? `${employee.person.name} · folha ${employee.employment.payroll || pk}` : undefined,
  );
  const [idx, setIdx] = useState(0);
  const [data, setData] = useState<TimesheetData | null>(null);
  const [cachedAt, setCachedAt] = useState<number | true | null>(null);
  const [msg, setMsg] = useState('');
  const [loading, setLoading] = useState(false);
  const [expanded, setExpanded] = useState<Set<string>>(new Set());
  const [requests, setRequests] = useState<HrRequest[]>([]);
  const pdf = usePdfLoader();

  const load = useCallback(async () => {
    if (!api || !pk) return;
    const key = MetaKey.timesheet(pk, idx);
    setLoading(true);
    setMsg('');
    try {
      const timesheet = await fetchTimesheet(api, pk, idx);
      setData(timesheet);
      setCachedAt(null);
      await saveMeta(key, {
        value: timesheet,
        savedAt: Date.now(),
      } satisfies CachedValue<TimesheetData>);
    } catch (error) {
      const cached = await readMeta<CachedValue<TimesheetData>>(key);
      setData(cached ? cached.value : null);
      setCachedAt(cached ? (cached.savedAt ?? true) : null);
      if (error instanceof RequestError && error.needsFace)
        setMsg('Para ver o espelho, reconheça o rosto de novo com internet.');
    } finally {
      setLoading(false);
    }
    // my requests to HR: pending ones and the ones decided in the last days
    try {
      setRequests(
        recentRequests(
          await fetchHrRequests(api, pk),
          Date.now(),
          DECIDED_REQUEST_VISIBLE_DAYS * DAY_MS,
        ),
      );
    } catch {
      setRequests([]);
    }
  }, [api, pk, idx]);

  useDeferredLoad(load);

  async function cancelRequest(id: number) {
    try {
      const message = await cancelHrRequest(api!, pk, id);
      toast(message || 'Pedido cancelado', 'ok');
      load();
    } catch (error) {
      toast(errorMessage(error), 'err');
    }
  }

  async function periodList() {
    const periods = data?.periods ?? [];
    if (!periods.length) return;
    const choice = await openSheet({
      title: 'Períodos',
      sub: 'O atual e os períodos apurados do histórico de fechamento.',
      options: periods.map((period, i) => ({
        v: String(i),
        icon: i === 0 ? 'clock' : 'cal',
        title: `${toBrDate(period.start)} a ${toBrDate(period.end)}`,
        sub: i === 0 ? 'Atual — aberto, em apuração' : 'Apurado (histórico de fechamento)',
        sel: i === idx,
      })),
      buttons: [CLOSE_BUTTON],
    });
    if (choice.v) setIdx(parseInt(choice.v, 10));
  }

  const openPdf = () => {
    if (!api) return;
    pdf.open(async (session) => {
      const file = await fetchTimesheetPdf(session, pk, idx);
      return { base64: file.base64, name: file.name, sub: employee?.person.name };
    });
  };

  return {
    employee,
    idx,
    setIdx,
    data,
    cachedAt,
    msg,
    loading,
    expanded,
    setExpanded,
    requests,
    pdf,
    load,
    cancelRequest,
    periodList,
    openPdf,
  };
}
