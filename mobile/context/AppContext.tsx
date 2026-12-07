/*
 * App state: the paired device, the faces of the base, the network time, the employee credential and who is
 * recognized right now. Screens use useApp(); rules live in services/ and data access in storage/.
 */
import { MINUTE_MS } from '@/constants/time';
import { PAIRING_HEALTH_TIMEOUT_MS, PAIRING_ME_TIMEOUT_MS } from '@/constants/timeouts';
import { errorMessage } from '@/utils/errors';
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { checkHealth, fetchDeviceIdentity, type DeviceIdentity } from '@/api/auth';
import { requestCredential as fetchCredential } from '@/api/employee';
import { RequestError } from '@/api/request';
import type { DeviceSession } from '@/api/session';
import { groupPeople, type Person, type Employment } from '@/services/recognition';
import type { Employee, EmployeeCredential } from '@/types/face';
import type { Nr1Reading } from '@/types/nr1';
import { MetaKey } from '@/storage/keys';
import { emptyClock, type Clock } from '@/services/clock';
import { enrichFace } from '@/services/enrichment';
import { registerPunch as registerPunchService } from '@/services/punch';
import { cleanBase, pairingProblem } from '@/services/qr';
import { pendingDocumentsOf } from '@/services/timeClock';
import {
  deleteAll,
  saveMeta,
  saveClock,
  readFaces,
  readMeta,
  readClock,
  lastPunch,
  type Punch,
} from '@/storage/database';
import {
  deleteDevice,
  saveDevice,
  saveMode,
  readDevice,
  type Device,
  type Mode,
} from '@/storage/secrets';
import { downloadFaces } from '@/services/sync';
import { useAppSync } from '@/hooks/useAppSync';
import { credentialCovers, nextEmployee } from '@/utils/appState';
import type { LastMatch } from '@/utils/enrichment';

export type { Employee } from '@/types/face';

interface Context {
  loaded: boolean;
  device: Device | null;
  company: string;
  /** device name in the panel (Dispositivos), shown under the company name in the menu */
  deviceName: string;
  /** device session for the api/<domain> calls (null = not paired) */
  api: DeviceSession | null;
  people: Person[];
  online: boolean;
  syncing: boolean;
  /** the panel deactivated the device: punches stay stored on the phone (it does not disconnect by itself) */
  revoked: boolean;
  /** text of the camera status bar */
  statusText: string;
  /** documents waiting for the recognized employee's signature (badge on the Documents button) */
  pendingDocs: number;
  countDocs: () => Promise<number>;
  employee: Employee | null;
  connect: (base: string, token: string, mode: Mode) => Promise<void>;
  disconnect: () => Promise<void>;
  switchMode: (m: Mode) => Promise<void>;
  /** true when it reached the server */
  sync: (forceFaces?: boolean) => Promise<boolean>;
  /** reason of the last failed sync (notice of the Sync button) */
  syncError: () => string;
  /** how many people are on the device NOW (the `people` state only changes on the next render) */
  countPeople: () => number;
  recognized: (p: Person, descriptor: number[], distance?: number) => void;
  chooseEmployment: (v: Employment) => void;
  signOut: () => void;
  /** timeoutMs: how long after the recognition the punch is still accepted (the 2.x confirmation may take longer) */
  registerPunch: (face?: Nr1Reading | null, timeoutMs?: number) => Promise<Punch>;
  lastPunchOf: (p: Person) => Promise<string | null>;
  reloadFaces: () => Promise<void>;
}

const Ctx = createContext<Context | null>(null);

/** a punch by the same person less than this ago is not repeated */
export const ALREADY_PUNCHED_MS = MINUTE_MS;

/** offset from the server clock (outside React: it changes no screen, only the time of the next punch) */
const clock: { current: Clock } = { current: emptyClock() };
function syncDeviceClock(value: Clock, save = true): void {
  clock.current = value;
  if (save) saveClock(value).catch(() => {});
}

export function AppProvider({ children }: { children: ReactNode }) {
  const [loaded, setLoaded] = useState(false);
  const [device, setDevice] = useState<Device | null>(null);
  const [company, setCompany] = useState('');
  const [deviceName, setDeviceName] = useState('');
  const [revoked, setRevoked] = useState(false);
  const [statusText, setStatusText] = useState('Verificando rede…');
  const [pendingDocs, setPendingDocs] = useState(0);
  const peopleCount = useRef(0);
  const [people, setPeople] = useState<Person[]>([]);
  const [online, setOnline] = useState(false);
  const [employee, setEmployee] = useState<Employee | null>(null);
  const [credential, setCredential] = useState<EmployeeCredential | null>(null);

  const api = useMemo<DeviceSession | null>(
    () =>
      device
        ? { base: device.base, token: device.token, credential, onClockSync: syncDeviceClock }
        : null,
    [device, credential],
  );

  const reloadPeople = useCallback(async () => {
    const grouped = groupPeople(await readFaces());
    peopleCount.current = grouped.length;
    setPeople(grouped);
  }, []);

  useEffect(() => {
    (async () => {
      try {
        const stored = await readDevice();
        setDevice(stored);
        if (stored) {
          syncDeviceClock((await readClock()) ?? emptyClock(), false);
          setCompany((await readMeta<string>(MetaKey.companyName)) ?? '');
          setDeviceName((await readMeta<string>(MetaKey.deviceName)) ?? '');
          await reloadPeople();
        }
      } finally {
        setLoaded(true);
      }
    })();
  }, [reloadPeople]);

  const disconnect = useCallback(async () => {
    await deleteAll().catch(() => {});
    await deleteDevice();
    setDevice(null);
    setPeople([]);
    setEmployee(null);
    setCredential(null);
    setPendingDocs(0);
  }, []);

  const { sync, syncing, lastError } = useAppSync({
    api,
    device,
    revoked,
    setRevoked,
    reloadPeople,
    peopleCount,
    setOnline,
    setStatusText,
    setCompany,
    setDeviceName,
  });

  const connect = useCallback(
    async (givenBase: string, token: string, mode: Mode) => {
      const base = cleanBase(givenBase);
      const problem = pairingProblem({ base, token });
      if (problem) throw new Error(problem);
      const pairing: DeviceSession = { base, token };
      if (!(await checkHealth(pairing, PAIRING_HEALTH_TIMEOUT_MS)))
        throw new Error(
          `Servidor não encontrado em ${base}. Confira a internet ou o Wi-Fi e se o endereço está certo.`,
        );
      let identity: DeviceIdentity;
      try {
        identity = await fetchDeviceIdentity(pairing, PAIRING_ME_TIMEOUT_MS);
      } catch (error) {
        throw new Error(
          error instanceof RequestError && error.revoked
            ? 'Token recusado: aparelho inválido ou desativado no painel. Gere um novo QR.'
            : errorMessage(error),
        );
      }
      const previous = await readDevice();
      if (previous && previous.token !== token) await deleteAll().catch(() => {});
      const paired: Device = { base, token, mode };
      await saveDevice(paired);
      await saveMeta(MetaKey.companyName, identity.companyName);
      await saveMeta(MetaKey.tenant, identity.tenant);
      await saveMeta(MetaKey.deviceName, identity.deviceName);
      setDeviceName(identity.deviceName);
      setCompany(identity.companyName);
      setDevice(paired);
      try {
        await downloadFaces(pairing);
        await reloadPeople();
      } catch {
        /* downloaded on the next sync */
      }
    },
    [reloadPeople],
  );

  const switchMode = useCallback(
    async (mode: Mode) => {
      if (!device) return;
      await saveMode(mode);
      setDevice({ ...device, mode });
      setEmployee(null);
    },
    [device],
  );

  const requestCredential = useCallback(
    async (person: Person, descriptor: number[]) => {
      if (!api) return;
      try {
        setCredential(
          await fetchCredential(
            api,
            person.employments.map((employment) => Number(employment.pk)),
            descriptor,
          ),
        );
      } catch {
        /* no internet: the punch works offline; the employee's data (timesheet, requests) asks for the face again */
      }
    },
    [api],
  );

  const lastMatch = useRef<LastMatch | null>(null);
  const recognized = useCallback(
    (person: Person, descriptor: number[], distance?: number) => {
      lastMatch.current =
        descriptor.length && distance != null ? { key: person.key, descriptor, distance } : null;
      setEmployee((current) => nextEmployee(current, person, device?.mode, Date.now));
      if (!credentialCovers(credential, person.employments[0]?.pk ?? '', Date.now()))
        requestCredential(person, descriptor);
    },
    [device?.mode, credential, requestCredential],
  );

  const countDocs = useCallback(async (): Promise<number> => {
    const pk = employee?.employment.pk;
    if (!pk) return 0;
    const count = await pendingDocumentsOf(api, pk);
    setPendingDocs(count);
    return count;
  }, [api, employee?.employment.pk]);

  const chooseEmployment = useCallback(
    (v: Employment) => setEmployee((c) => (c ? { ...c, employment: v } : c)),
    [],
  );
  const signOut = useCallback(() => {
    setEmployee(null);
    setCredential(null);
    setPendingDocs(0);
  }, []);

  /** learns the face sample of a safe punch reading (services/enrichment.ts); the state gets a new person object */
  const enrich = useCallback(
    async (person: Person, pk: string) => {
      const match = lastMatch.current;
      lastMatch.current = null;
      const learned = await enrichFace(person, pk, match, people, api);
      if (learned)
        setPeople((current) => current.map((item) => (item.key === learned.key ? learned : item)));
    },
    [api, people],
  );

  const lastPunchOf = useCallback((p: Person) => lastPunch(p.employments.map((v) => v.pk)), []);

  const registerPunch = useCallback(
    async (face: Nr1Reading | null = null, windowMs?: number): Promise<Punch> => {
      const punch = await registerPunchService(employee, clock.current, face, windowMs);
      if (employee) enrich(employee.person, employee.employment.pk).catch(() => {});
      sync().catch(() => {});
      return punch;
    },
    [employee, sync, enrich],
  );

  const syncError = useCallback(() => lastError.current, [lastError]);
  const countPeople = useCallback(() => peopleCount.current, []);

  const value = useMemo<Context>(
    () => ({
      loaded,
      device,
      company,
      deviceName,
      api,
      people,
      online,
      syncing,
      revoked,
      statusText,
      pendingDocs,
      countDocs,
      employee,
      connect,
      disconnect,
      switchMode,
      sync,
      syncError,
      countPeople,
      recognized,
      chooseEmployment,
      signOut,
      registerPunch,
      lastPunchOf,
      reloadFaces: reloadPeople,
    }),
    [
      loaded,
      device,
      company,
      deviceName,
      api,
      people,
      online,
      syncing,
      revoked,
      statusText,
      pendingDocs,
      countDocs,
      employee,
      connect,
      disconnect,
      switchMode,
      sync,
      syncError,
      countPeople,
      recognized,
      chooseEmployment,
      signOut,
      registerPunch,
      lastPunchOf,
      reloadPeople,
    ],
  );
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useApp(): Context {
  const context = useContext(Ctx);
  if (!context) throw new Error('useApp outside AppProvider');
  return context;
}
