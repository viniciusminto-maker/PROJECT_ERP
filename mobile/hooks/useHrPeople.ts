/* People manager grant, the list of employees and the photos queued on this device. */
import { errorMessage } from '@/utils/errors';
import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchHrPeople, requestManagerGrant } from '@/api/hr';
import { RequestError, isNetworkError } from '@/api/request';
import { saveMeta, readMeta, metasWithPrefix } from '@/storage/database';
import { type PendingHrPhoto } from '@/services/sync';
import { MetaKey } from '@/storage/keys';
import { useApp } from '@/context/AppContext';
import { useSubtitle } from '@/hooks/useSubtitle';
import { PhotoFilter, type HrPerson, type ManagerSession, type StoredGrant } from '@/utils/hr';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

/** the employee credential arrives right after the recognition: the grant is asked again this many times */
const GRANT_ATTEMPTS = 3;

export function useHrPeople() {
  const app = useApp();
  const { api, employee } = app;
  const pk = employee?.employment.pk ?? '';
  useSubtitle(employee ? 'Gestor de pessoas: ' + employee.person.name : undefined);
  const [session, setSession] = useState<ManagerSession | null>(null);
  const [refusal, setRefusal] = useState('');
  const [q, setQ] = useState('');
  const [filter, setFilter] = useState<PhotoFilter>(PhotoFilter.All);
  const [all, setAll] = useState<HrPerson[]>([]);
  const [pending, setPending] = useState<Set<string>>(new Set());
  const [msg, setMsg] = useState('');
  const [person, setPerson] = useState<HrPerson | null>(null);
  const attempts = useRef(0);

  // grant: the server checks the face (employee credential) and whether this employee is a people manager. Until the
  // credential arrives the request comes back 403 and is made again when the session changes (new credential).
  useEffect(() => {
    if (!api || !pk || session) return;
    let alive = true;
    (async () => {
      try {
        const grant = await requestManagerGrant(api, pk);
        await saveMeta(MetaKey.hrManager(pk), grant satisfies StoredGrant);
        if (alive) setSession({ manager: grant.name, grant: grant.grant, online: true });
      } catch (error) {
        if (!alive) return;
        if (isNetworkError(error)) {
          const stored = await readMeta<StoredGrant>(MetaKey.hrManager(pk));
          if (stored && new Date(stored.expiresAt) > new Date())
            setSession({ manager: stored.name, grant: stored.grant, online: false });
          else
            setRefusal(
              'Sem internet: o gestor de pessoas precisa entrar uma vez com internet neste aparelho (a liberação vale 7 dias).',
            );
          return;
        }
        if (
          error instanceof RequestError &&
          error.needsFace &&
          attempts.current++ < GRANT_ATTEMPTS
        ) {
          setRefusal('Conferindo o rosto no servidor…');
          return;
        }
        setRefusal(errorMessage(error));
      }
    })();
    return () => {
      alive = false;
    };
  }, [api, pk, session]);

  const load = useCallback(async () => {
    if (!session || !api) return;
    setMsg('');
    let list: HrPerson[] | null = null;
    if (session.online) {
      try {
        list = await fetchHrPeople(api, session.grant);
        await saveMeta(MetaKey.hrPeople, list);
      } catch (error) {
        if (!isNetworkError(error)) setMsg(errorMessage(error));
      }
    }
    if (!list) {
      list = (await readMeta<HrPerson[]>(MetaKey.hrPeople)) ?? [];
      if (!list.length)
        setMsg('Lista de colaboradores não guardada neste aparelho. Entre uma vez com internet.');
    }
    setAll(list);
    setPending(
      new Set(
        (await metasWithPrefix<PendingHrPhoto>(MetaKey.hrPendingPhotoPrefix)).map(
          (entry) => entry.value.pk,
        ),
      ),
    );
  }, [session, api]);

  useDeferredLoad(load);

  return {
    app,
    session,
    refusal,
    q,
    setQ,
    filter,
    setFilter,
    all,
    pending,
    msg,
    person,
    setPerson,
    load,
  };
}
