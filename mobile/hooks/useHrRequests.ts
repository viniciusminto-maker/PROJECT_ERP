/* Data and actions of the requests to HR screen: my requests, the events of a day, sending and cancelling. */
import { useCallback, useState } from 'react';
import {
  DayEventOrigin,
  cancelHrRequest,
  createHrRequest,
  fetchHrRequests,
  fetchTimesheet,
  type HrRequest,
  type NewHrRequest,
} from '@/api/timesheet';
import { RequestError } from '@/api/request';
import { useApp } from '@/context/AppContext';
import { errorMessage } from '@/utils/errors';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

export interface ExcusableEvent {
  id: number;
  description: string;
  total: string;
}

/** the calculation of the current period has the events of the days */
const CURRENT_PERIOD = 0;

export const requestErrorMessage = (error: unknown) =>
  error instanceof RequestError && error.needsFace
    ? 'Reconheça o rosto de novo com internet para fazer pedidos.'
    : errorMessage(error);

export function useHrRequests() {
  const { api, employee } = useApp();
  const pk = employee?.employment.pk ?? '';
  const [list, setList] = useState<HrRequest[]>([]);
  const [loading, setLoading] = useState(false);
  const [msg, setMsg] = useState('');
  const [ok, setOk] = useState('');

  const load = useCallback(async () => {
    if (!api || !pk) return;
    setLoading(true);
    try {
      setList(await fetchHrRequests(api, pk));
      setMsg('');
    } catch (error) {
      setMsg(requestErrorMessage(error));
    } finally {
      setLoading(false);
    }
  }, [api, pk]);

  useDeferredLoad(load);

  /** calculated events of a day that can be excused (the ones that came from an excuse are left out) */
  const excusableEvents = useCallback(
    async (day: string): Promise<ExcusableEvent[]> => {
      if (!api || !pk) return [];
      const timesheet = await fetchTimesheet(api, pk, CURRENT_PERIOD);
      const dayEvents = (timesheet.days ?? []).find((item) => item.date === day)?.events ?? [];
      return dayEvents
        .filter((event) => event.id && event.origin !== DayEventOrigin.Excuse)
        .map((event) => ({
          id: Number(event.id),
          description: event.description,
          total: event.total,
        }));
    },
    [api, pk],
  );

  /** true when sent */
  async function send(request: Omit<NewHrRequest, 'pk'>): Promise<boolean> {
    if (!api) return false;
    try {
      const message = await createHrRequest(api, { ...request, pk });
      setOk(message ?? 'Pedido enviado ao RH.');
      load();
      return true;
    } catch (error) {
      setMsg(requestErrorMessage(error));
      return false;
    }
  }

  async function cancel(id: number) {
    if (!api) return;
    try {
      const message = await cancelHrRequest(api, pk, id);
      setOk(message ?? 'Pedido cancelado.');
      load();
    } catch (error) {
      setMsg(requestErrorMessage(error));
    }
  }

  return {
    employee,
    hasSession: !!api,
    list,
    loading,
    msg,
    setMsg,
    ok,
    setOk,
    load,
    excusableEvents,
    send,
    cancel,
  };
}
