/* Calls and mappers of the api/<domain> modules against the new API contract (docs/contrato/*.md). */
import { test, afterEach } from 'node:test';
import assert from 'node:assert/strict';
import { checkHealth, fetchDeviceIdentity } from './auth/index.ts';
import { findByCpf, requestCredential } from './employee/index.ts';
import {
  downloadFaces,
  isGrantError,
  registerFace,
  removeFace,
  sendFaceSample,
} from './faces/index.ts';
import { uploadPunches } from './punches/index.ts';
import { fetchReceiptPdf } from './receipts/index.ts';
import {
  fetchHrMessages,
  fetchPendingDocumentsCount,
  markHrMessageRead,
} from './timeClock/index.ts';
import { DocumentStatus, fetchDocument, fetchDocuments, signDocument } from './documents/index.ts';
import { fetchHrPeople, fetchHrPhoto, requestManagerGrant } from './hr/index.ts';
import {
  cancelHrRequest,
  createHrRequest,
  fetchHrRequests,
  fetchTimesheet,
  fetchTimesheetPdf,
  RequestStatus,
  RequestType,
} from './timesheet/index.ts';
import { fetchMyPpe, fetchPpeTerm } from './ppe/index.ts';
import {
  cancelMovement,
  fetchBundle,
  fetchDashboard,
  fetchEmployee,
  fetchInventory,
  fetchMovementsReport,
  fetchPendingMovements,
  fetchWarehouseCredential,
  saveMaterial,
  searchEmployees,
} from './warehouse/index.ts';
import { movementBodyToApi } from './warehouse/mapper.ts';
import type { DeviceSession } from './session.ts';
import type { Nr1Reading } from '../types/nr1.ts';
import {
  ListedMovementType,
  MovementStatus,
  MovementType,
  WarehouseAccessType,
  type WarehouseContext,
} from '../types/warehouse.ts';

const realFetch = globalThis.fetch;
afterEach(() => {
  globalThis.fetch = realFetch;
});

interface Sent {
  path: string;
  method: string;
  headers: Record<string, string>;
  body: unknown;
}

/** stubs fetch: records the calls; answers come in order (204 = empty body) */
function stubFetch(...answers: { status?: number; body?: unknown }[]): Sent[] {
  const sent: Sent[] = [];
  globalThis.fetch = (async (url: string, init: RequestInit) => {
    sent.push({
      path: url.replace(BASE, ''),
      method: String(init.method),
      headers: init.headers as Record<string, string>,
      body: init.body === undefined ? undefined : JSON.parse(String(init.body)),
    });
    const answer = answers.shift() ?? {};
    const status = answer.status ?? 200;
    return new Response(status === 204 ? null : JSON.stringify(answer.body ?? {}), {
      status,
      headers: { 'Content-Type': 'application/json' },
    });
  }) as typeof fetch;
  return sent;
}

const BASE = 'https://srv';
const credential = { token: 'cred', pks: ['7', '8'], expiresAt: Date.now() + 60_000 };
const session: DeviceSession = { base: BASE, token: 'dvc_1', credential };

/* ---------------- pairing / auth ---------------- */

test('device identity (me) and health in the new fields', async () => {
  stubFetch({ body: { tenant: 't1', companyName: 'ACME', deviceName: 'Portaria', device: true } });
  assert.deepEqual(await fetchDeviceIdentity(session, 1000), {
    tenant: 't1',
    companyName: 'ACME',
    deviceName: 'Portaria',
  });
  let clock = 0;
  const sent = stubFetch({ body: { status: 'ok', timestamp: 1_800_000_000_000, degraded: false } });
  assert.equal(
    await checkHealth({ ...session, onClockSync: (sync) => (clock = sync.offsetMs ?? 0) }, 1000),
    true,
  );
  assert.equal(sent[0]!.path, '/api/health');
  assert.notEqual(clock, 0);
  stubFetch({
    status: 500,
    body: { status: 500, message: 'banco indisponível', code: 'DATABASE_UNAVAILABLE' },
  });
  assert.equal(await checkHealth(session, 1000), false);
});

/* ---------------- employee credential, CPF ---------------- */

test('employee credential: new body and answer', async () => {
  const sent = stubFetch({ body: { credential: 'c1', expiresAt: 123, employeeIds: [7, 8] } });
  assert.deepEqual(await requestCredential(session, [7, 8], [0.1, 0.2]), {
    token: 'c1',
    expiresAt: 123,
    pks: ['7', '8'],
  });
  assert.equal(sent[0]!.path, '/api/app/credential');
  assert.deepEqual(sent[0]!.body, {
    employeeId: 7,
    linkedEmployeeIds: [8],
    faceDescriptor: [0.1, 0.2],
  });
});

test('CPF lookup: the person comes at the top of the answer with "links"', async () => {
  stubFetch({
    body: {
      key: 'cpf:x',
      name: 'Ana',
      cpfHash: 'h',
      links: [
        {
          id: 7,
          payrollCode: '12',
          badge: 3,
          company: 'ACME',
          jobTitle: 'Op',
          cnpj: '1',
          linkNumber: '2',
        },
      ],
    },
  });
  assert.deepEqual(await findByCpf(session, '123'), {
    key: 'cpf:x',
    name: 'Ana',
    employments: [
      { pk: '7', payroll: '12', badge: 3, company: 'ACME', number: '2', cnpj: '1', role: 'Op' },
    ],
  });
  stubFetch({ status: 404, body: { status: 404, message: 'não encontrada', code: 'NOT_FOUND' } });
  await assert.rejects(findByCpf(session, '123'), /não encontrada/);
});

/* ---------------- faces and punches sync ---------------- */

test('faces: list as an array, registration/removal/sample bodies, grant error by code', async () => {
  const descriptor = Array.from({ length: 128 }, (_, i) => i / 1000);
  const sent = stubFetch(
    {
      body: [
        {
          employeeId: 7,
          name: 'Ana',
          descriptor: JSON.stringify([descriptor]),
          baseSamples: 1,
          group: 'g1',
          links: [{ employeeId: 7, payrollCode: '1', nr1: true }],
          nr1: true,
        },
        { employeeId: 8, name: 'Sem rosto', descriptor: null },
      ],
    },
    { body: { hasDescriptor: true } },
    { body: { updated: 1 } },
    { body: { saved: true } },
  );
  const faces = await downloadFaces(session);
  assert.equal(faces.length, 1);
  assert.equal(faces[0]!.group, 'g1');
  assert.deepEqual(faces[0]!.employments, [{ pk: '7', payroll: '1', nr1: true }]);
  await registerFace(session, {
    grant: 'g',
    pk: '7',
    imageBase64: 'img',
    descriptors: [descriptor],
    force: true,
    takenAt: '2026-11-23T10:00:00Z',
  });
  await removeFace(session, 'g', '7');
  await sendFaceSample(session, '7', descriptor);
  assert.deepEqual(
    sent.map((call) => call.path),
    [
      '/api/sync/faces',
      '/api/sync/faces/registration',
      '/api/sync/faces/remove',
      '/api/sync/faces/sample',
    ],
  );
  assert.deepEqual(sent[1]!.body, {
    personId: 7,
    grant: 'g',
    imageBase64: 'img',
    descriptors: [descriptor],
    force: true,
    doneAt: '2026-11-23T10:00:00Z',
  });
  assert.deepEqual(sent[2]!.body, { grant: 'g', employeeId: 7 });
  assert.deepEqual(sent[3]!.body, { employeeId: 7, descriptor });
  assert.equal(isGrantError({ status: 403, message: 'vencida', code: 'GRANT_INVALID' }), true);
  assert.equal(isGrantError({ erroGrant: true }), false);
});

test('punches: new body (the NR-1 reading goes as measured) and the answer by localId', async () => {
  const sent = stubFetch({
    body: {
      accepted: { L1: '000000123' },
      duplicates: ['L2'],
      rejected: { L3: 'colaborador não encontrado' },
      receipts: {
        L1: {
          title: 'Comprovante',
          serial: 'APK:L1',
          nsr: '000000123',
          employer: { name: 'ACME', doc: '00.000.000/0001-00', cno: null },
          worker: { name: 'Ana', doc: '***.456.789-**', cno: null },
          location: 'Matriz',
          punchTime: '23/11/2026 10:00:00',
          recordedAt: '23/11/2026 10:00:01',
          inpi: 'BR1',
          hash: 'abc',
          signed: true,
        },
        L2: null,
      },
    },
  });
  const face: Nr1Reading = {
    mouthCurve: 0.1,
    mouthOpening: 0.15,
    eyeOpening: 0.2,
    browHeight: 0.3,
    foreheadHeight: 0.4,
    browGap: 0.25,
    smileLift: null,
    scale: 2,
    confidence: 0.9,
    samples: 4,
    smileSamples: 0,
    stability: 80,
    serenity: 71.5,
    summary: { title: 'Feição neutra e estável', detail: 'Rosto firme.' },
  };
  const result = await uploadPunches(session, [
    {
      localId: 'L1',
      pk: '7',
      name: 'Ana',
      punchedAt: '2026-11-23T10:00:00.000Z',
      status: 'pending',
      nsr: null,
      message: null,
      attempts: 0,
      geo: { lat: -21, lng: -48, accuracy: 12 },
      face,
    },
  ]);
  assert.equal(sent[0]!.path, '/api/sync/punches');
  assert.deepEqual(sent[0]!.body, {
    punches: [
      {
        localId: 'L1',
        employeeId: 7,
        punchTime: '2026-11-23T10:00:00.000Z',
        geo: { lat: -21, lng: -48, accuracy: 12 },
        // the server contract keeps the Portuguese keys of the NR-1 reading
        face: {
          bocaCurvaRel: 0.1,
          bocaAbertRel: 0.15,
          olhoRel: 0.2,
          sobraRel: 0.3,
          sobRel: 0.4,
          rugaRel: 0.25,
          sorriso: null,
          regua: 2,
          confianca: 0.9,
          amostras: 4,
          sorrisoAmostras: 0,
          estabilidade: 80,
          serenidade: 71.5,
          quadro: { titulo: 'Feição neutra e estável', detalhe: 'Rosto firme.' },
        },
      },
    ],
  });
  assert.deepEqual(result.accepted, { L1: '000000123' });
  assert.deepEqual(result.duplicates, ['L2']);
  assert.deepEqual(result.rejected, { L3: 'colaborador não encontrado' });
  assert.deepEqual(result.receipts, {
    L1: {
      title: 'Comprovante',
      punchedAt: '23/11/2026 10:00:00',
      nsr: '000000123',
      series: 'APK:L1',
      hash: 'abc',
      location: 'Matriz',
      inpi: 'BR1',
      signed: true,
      employer: { name: 'ACME', document: '00.000.000/0001-00' },
      worker: { name: 'Ana', cpf: '***.456.789-**' },
    },
  });
});

/* ---------------- receipt, messages, documents ---------------- */

test('receipt PDF: employeeId/serial in the query, data/fileName in the answer', async () => {
  const sent = stubFetch({
    body: { data: { title: 'T', serial: 'S' }, fileName: 'c.pdf', pdfBase64: 'JVB' },
  });
  const pdf = await fetchReceiptPdf(session, '7', '123', { series: 'APK:L1', hash: 'h' });
  assert.equal(sent[0]!.path, '/api/app/receipt?employeeId=7&nsr=123&serial=APK%3AL1&hash=h');
  assert.equal(sent[0]!.headers['X-Colaborador'], 'cred');
  assert.deepEqual(pdf, { receipt: { title: 'T', series: 'S' }, name: 'c.pdf', base64: 'JVB' });
});

test('HR messages, read (204) and pending documents count', async () => {
  const sent = stubFetch(
    {
      body: [
        { id: 1, text: 'Olá', mode: 'once', durationSeconds: 8 },
        { id: 2, text: 'Sempre', mode: 'always', durationSeconds: null },
      ],
    },
    { status: 204 },
    { body: { items: [], pendingCount: 3 } },
  );
  assert.deepEqual(await fetchHrMessages(session, '7'), [
    { id: 1, text: 'Olá', durationS: 8 },
    { id: 2, text: 'Sempre' },
  ]);
  await markHrMessageRead(session, 1, '7');
  assert.equal(await fetchPendingDocumentsCount(session, '7'), 3);
  assert.deepEqual(
    sent.map((call) => [call.method, call.path]),
    [
      ['GET', '/api/app/messages?personId=7'],
      ['POST', '/api/app/messages/1/read'],
      ['GET', '/api/app/documents?personId=7'],
    ],
  );
});

test('documents: list, one document and the signature in the new fields', async () => {
  const sent = stubFetch(
    {
      body: {
        items: [
          {
            signatureId: 5,
            title: 'Holerite',
            description: null,
            type: 'pdf',
            source: 'manual',
            periodStart: '2026-10-01',
            periodEnd: '2026-10-31',
            publishedAt: '2026-11-01T08:00:00',
            status: 'signed',
            signedAt: '2026-11-02T09:00:00',
          },
          { signatureId: 6, title: 'Termo', status: 'pending', publishedAt: '2026-11-03T08:00:00' },
        ],
        pendingCount: 1,
      },
    },
    {
      body: {
        signatureId: 6,
        title: 'Termo',
        status: 'pending',
        type: 'pdf',
        pdfBase64: 'JVB',
        html: null,
        position: { page: 2, x: 0.1, y: 0.2, w: 0.3, h: 0.1, html: null },
      },
    },
    { body: { similarity: 92.5, message: 'Documento assinado.' } },
  );
  const list = await fetchDocuments(session, '7');
  assert.deepEqual(list[0], {
    id: 5,
    title: 'Holerite',
    description: undefined,
    status: DocumentStatus.Signed,
    start: '2026-10-01',
    end: '2026-10-31',
    publishedAt: '2026-11-01T08:00:00',
    signedAt: '2026-11-02T09:00:00',
  });
  assert.equal(list[1]!.status, 'pending');
  const doc = await fetchDocument(session, '7', 6);
  assert.equal(doc.format, 'pdf');
  assert.deepEqual(doc.signaturePosition, { page: 2, x: 0.1, y: 0.2, w: 0.3, h: 0.1 });
  const message = await signDocument(session, '7', 6, {
    signature: 'data:image/png;base64,x',
    photo: 'data:image/jpeg;base64,y',
    descriptor: [0.1],
    geo: { lat: 1, lng: 2, accuracy: 5 },
    deviceLabel: 'PROJECT_ERP 3.2.0',
  });
  assert.equal(message, 'Documento assinado.');
  assert.deepEqual(
    sent.map((call) => call.path),
    [
      '/api/app/documents?personId=7',
      '/api/app/documents/6?personId=7',
      '/api/app/documents/6/sign',
    ],
  );
  assert.deepEqual(sent[2]!.body, {
    personId: 7,
    signature: 'data:image/png;base64,x',
    photo: 'data:image/jpeg;base64,y',
    descriptor: [0.1],
    geo: { lat: 1, lng: 2, accuracy: 5 },
    device: 'PROJECT_ERP 3.2.0',
  });
});

/* ---------------- people manager (RH) ---------------- */

test('people manager: grant, list (array) and photo', async () => {
  const sent = stubFetch(
    { body: { grant: 'g', expiresAt: '2026-11-30T10:00:00', name: 'Gestor' } },
    {
      body: [
        {
          id: 7,
          name: 'Ana',
          badge: 3,
          payrollCode: '1',
          jobTitle: 'Op',
          hasFace: true,
          hasDescriptor: false,
        },
      ],
    },
    { body: { photo: 'data:image/jpeg;base64,x' } },
  );
  assert.deepEqual(await requestManagerGrant(session, '9'), {
    grant: 'g',
    expiresAt: '2026-11-30T10:00:00',
    name: 'Gestor',
  });
  assert.deepEqual(await fetchHrPeople(session, 'g'), [
    {
      id: '7',
      name: 'Ana',
      badge: 3,
      role: 'Op',
      payroll: '1',
      hasFace: true,
      hasDescriptor: false,
    },
  ]);
  assert.equal(await fetchHrPhoto(session, 'g', '7'), 'data:image/jpeg;base64,x');
  assert.deepEqual(sent[0]!.body, { employeeId: 9 });
  assert.deepEqual(sent[2]!.body, { grant: 'g', employeeId: 7 });
});

/* ---------------- timesheet and requests ---------------- */

test('timesheet: new route and parameters; requests list, create and cancel', async () => {
  const sent = stubFetch(
    {
      body: {
        grid: { period: { start: '2026-11-01', end: '2026-11-30' }, days: [] },
        periodSource: 'open',
        index: 0,
        periods: [],
      },
    },
    { body: { fileName: 'Espelho_Ana.pdf', pdfBase64: 'JVB' } },
    {
      body: [
        {
          id: 3,
          type: 'MISSING_PUNCH',
          day: '2026-11-03',
          status: 'REJECTED',
          answer: 'Não',
          createdAt: '2026-11-03T10:00:00',
        },
      ],
    },
    { status: 201, body: { id: 4, message: 'Pedido enviado ao RH.' } },
    { body: { message: 'Pedido cancelado.' } },
  );
  const data = await fetchTimesheet(session, '7', 2);
  assert.deepEqual(data.period, { start: '2026-11-01', end: '2026-11-30' });
  assert.equal(data.periodSource, 'open');
  assert.deepEqual(await fetchTimesheetPdf(session, '7', 2), {
    base64: 'JVB',
    name: 'Espelho_Ana.pdf',
  });
  const [request] = await fetchHrRequests(session, '7');
  assert.equal(request!.type, RequestType.Punch);
  assert.equal(request!.status, RequestStatus.Refused);
  assert.equal(
    await createHrRequest(session, {
      pk: '7',
      type: RequestType.Excuse,
      day: 'd',
      reason: 'rrr',
      eventId: 2,
    }),
    'Pedido enviado ao RH.',
  );
  assert.equal(await cancelHrRequest(session, '7', 4), 'Pedido cancelado.');
  assert.deepEqual(
    sent.map((call) => [call.method, call.path]),
    [
      ['GET', '/api/app/timeCalculation?employeeId=7&index=2'],
      ['GET', '/api/app/timeCalculation/pdf?employeeId=7&index=2'],
      ['GET', '/api/app/solicitations?employeeId=7'],
      ['POST', '/api/app/solicitations'],
      ['POST', '/api/app/solicitations/4/cancel'],
    ],
  );
  assert.deepEqual(sent[3]!.body, {
    employeeId: 7,
    type: 'ALLOWANCE',
    day: 'd',
    reason: 'rrr',
    eventId: 2,
  });
  assert.deepEqual(sent[4]!.body, { employeeId: 7 });
});

/* ---------------- my PPE ---------------- */

test('my PPE and the term in the new fields and codes', async () => {
  const sent = stubFetch(
    {
      body: {
        employee: { personId: 7, name: 'Ana', jobTitle: 'Op' },
        manager: true,
        possession: [
          {
            materialId: 1,
            description: 'BOTINA',
            caNumber: '123',
            type: 'EPI',
            hasPhoto: false,
            balance: 1,
            lastDelivery: '2026-11-01T10:00:00-03:00',
            nextReplacement: '2027-05-01',
          },
        ],
        profile: [],
        catalog: [],
        requests: [
          {
            id: 9,
            code: 'ENT-9',
            type: 'DELIVERY',
            status: 'COMPLETED',
            createdAt: 'c',
            completedAt: 'd',
            faceSimilarity: null,
            items: '1x BOTINA',
          },
          {
            id: 10,
            code: 'TRA-10',
            type: 'TRANSFER',
            status: 'IN_TRANSIT',
            createdAt: 'c',
            completedAt: null,
            items: '',
          },
          {
            id: 11,
            code: 'DEV-11',
            type: 'RETURN',
            status: 'PENDING',
            createdAt: 'c',
            completedAt: null,
            items: '',
          },
        ],
      },
    },
    { body: { code: 'ENT-9', type: 'DELIVERY', fileName: 'termo-ENT-9.pdf', pdfBase64: 'JVB' } },
  );
  const mine = await fetchMyPpe(session, '7');
  assert.deepEqual(mine.employee, { pk: 7, name: 'Ana', role: 'Op' });
  assert.equal(mine.isManager, true);
  assert.deepEqual(mine.holdings[0], {
    materialId: 1,
    description: 'BOTINA',
    ca: '123',
    balance: 1,
    lastDeliveryAt: '2026-11-01T10:00:00-03:00',
    nextReplacementAt: '2027-05-01',
  });
  assert.deepEqual(
    mine.movements.map((movement) => [movement.type, movement.status]),
    [
      [ListedMovementType.Delivery, MovementStatus.Completed],
      [ListedMovementType.Transport, MovementStatus.InTransit],
      [ListedMovementType.Return, MovementStatus.Pending],
    ],
  );
  assert.deepEqual(await fetchPpeTerm(session, '7', 9), {
    name: 'termo-ENT-9.pdf',
    pdfBase64: 'JVB',
    code: 'ENT-9',
  });
  assert.deepEqual(
    sent.map((call) => call.path),
    ['/api/app/ppe?personId=7', '/api/app/ppe/term/9?personId=7'],
  );
});

/* ---------------- warehouse ---------------- */

const manager: WarehouseContext = {
  base: BASE,
  deviceToken: 'dvc_1',
  access: { type: WarehouseAccessType.Manager, pk: '3', name: 'Gestor' },
};
const portal: WarehouseContext = {
  base: BASE,
  deviceToken: 'dvc_1',
  access: { type: WarehouseAccessType.Portal, login: 'maria', token: 'sess', credential: null },
};

test('warehouse credential: deviceToken in, credential/expiresAt out', async () => {
  const sent = stubFetch({ body: { credential: 'alm', expiresAt: '2026-12-23T10:00:00-03:00' } });
  assert.deepEqual(await fetchWarehouseCredential(BASE, 'sess', 'dvc_1'), {
    credential: 'alm',
    expiresAt: '2026-12-23T10:00:00-03:00',
  });
  assert.equal(sent[0]!.path, '/api/app/warehouse/credential');
  assert.equal(sent[0]!.headers.Authorization, 'Bearer sess');
  assert.deepEqual(sent[0]!.body, { deviceToken: 'dvc_1' });
});

test('offline bundle (manager): new fields, statuses shown with the text of before', async () => {
  const sent = stubFetch({
    body: {
      generatedAt: '2026-11-23T13:00:00Z',
      materials: [
        {
          id: 1,
          code: 'M1',
          description: 'BOTINA',
          type: 'EPI',
          caNumber: '123',
          caExpired: false,
          hasPhoto: true,
          replacementDays: 180,
          controlsStock: true,
          stock: 5,
          stockByWarehouse: { '1': 5 },
          inCirculation: 2,
        },
      ],
      people: [
        { personId: 7, name: 'Ana', badge: 3, jobTitle: 'Op', jobTitleId: 2, hasFace: true },
      ],
      profiles: [{ jobTitleId: 2, materialId: 1, quantity: 1, replacementDays: 180 }],
      possession: [
        { personId: 7, materialId: 1, balance: 1, lastDelivery: 'l', nextReplacement: 'n' },
      ],
      pending: [
        {
          id: 50,
          code: 'ENT-50',
          personId: 7,
          name: 'Ana',
          createdAt: 'c',
          createdBy: 'u',
          warehouse: '1',
          items: '1x BOTINA',
        },
      ],
      stock: [{ warehouse: '1', materialId: 1, quantity: 5 }],
      support: {
        warehouses: [{ code: '1', description: 'Central', active: true }],
        reasons: [
          { id: 9, code: 'X01', description: 'Dano', type: 3, returnsToStock: false, active: true },
        ],
      },
    },
  });
  const bundle = await fetchBundle(manager);
  assert.equal(sent[0]!.path, '/api/app/ppe/manager/offline?managerId=3');
  assert.equal(sent[0]!.headers.Authorization, 'Device dvc_1');
  assert.deepEqual(bundle.materials[0], {
    id: 1,
    code: 'M1',
    description: 'BOTINA',
    kind: 'EPI',
    ca: '123',
    caExpiresAt: undefined,
    caExpired: false,
    hasPhoto: true,
    exchangeDays: 180,
    tracksStock: true,
    stock: 5,
    stockByWarehouse: { '1': 5 },
    minimumStock: undefined,
    active: undefined,
  });
  assert.deepEqual(bundle.people[0], {
    pk: 7,
    name: 'Ana',
    badge: 3,
    role: 'Op',
    roleId: 2,
    company: undefined,
    hasFace: true,
  });
  assert.deepEqual(bundle.profiles, [{ roleId: 2, materialId: 1, quantity: 1, exchangeDays: 180 }]);
  assert.equal(bundle.holdings[0]!.personId, 7);
  assert.equal(bundle.pending[0]!.personId, 7);
  assert.deepEqual(bundle.stock, [{ warehouse: '1', materialId: 1, quantity: 5 }]);
  assert.equal(bundle.support.reasons[0]!.returnsToStock, false);
});

test('movement lists: pending deliveries, report, status and type texts as before', async () => {
  const sent = stubFetch(
    {
      body: [
        {
          id: 1,
          code: 'ENT-1',
          type: 'DELIVERY',
          status: 'PENDING',
          personId: 7,
          name: 'Ana',
          faceSimilarity: null,
          items: '',
          quantity: 1,
        },
        {
          id: 2,
          code: 'DEV-2',
          type: 'RETURN',
          status: 'PENDING',
          personId: 7,
          name: 'Ana',
          items: '',
          quantity: 1,
        },
      ],
    },
    {
      body: [
        { id: 3, type: 'DELIVERY', status: 'COMPLETED', faceSimilarity: 88.5, faceChecked: true },
        { id: 4, type: 'TRANSFER', status: 'IN_TRANSIT' },
        { id: 5, type: 'DELIVERY', status: 'CANCELLED' },
      ],
    },
  );
  const pending = await fetchPendingMovements(portal);
  assert.deepEqual(
    pending.map((movement) => movement.id),
    [1],
  );
  assert.equal(pending[0]!.status, MovementStatus.Pending);
  const report = await fetchMovementsReport(
    manager,
    '2026-11-01',
    '2026-11-30',
    MovementType.Delivery,
  );
  assert.deepEqual(
    report.map((movement) => [movement.type, movement.status, movement.similarity]),
    [
      [MovementType.Delivery, MovementStatus.Completed, 88.5],
      [ListedMovementType.Transport, MovementStatus.InTransit, undefined],
      [MovementType.Delivery, MovementStatus.Cancelled, undefined],
    ],
  );
  assert.equal(sent[0]!.path, '/api/ppe/movements?status=PENDING');
  assert.equal(sent[0]!.headers.Authorization, 'Bearer sess');
  assert.equal(
    sent[1]!.path,
    '/api/app/ppe/manager/movements?from=2026-11-01&to=2026-11-30&type=DELIVERY&managerId=3',
  );
});

test('employees, employee file, inventory, panel, material and cancel', async () => {
  const sent = stubFetch(
    {
      body: [
        { personId: 7, name: 'Ana', badge: null, jobTitle: 'Op', company: 'ACME', hasFace: true },
      ],
    },
    {
      body: {
        employee: {
          personId: 7,
          name: 'Ana',
          badge: 3,
          jobTitle: 'Op',
          jobTitleId: 2,
          company: 'ACME',
          companyId: 1,
          hasFace: true,
        },
        profile: [{ materialId: 1, quantity: 1, replacementDays: 180, profiles: 'Padrão' }],
        possession: [
          {
            materialId: 1,
            description: 'BOTINA',
            caNumber: '123',
            type: 'EPI',
            hasPhoto: false,
            balance: 1,
            lastDelivery: 'l',
            nextReplacement: 'n',
          },
        ],
        materials: [],
        history: [],
      },
    },
    {
      body: {
        warehouse: '1',
        items: [
          {
            id: 1,
            code: 'M1',
            description: 'BOTINA',
            caNumber: '123',
            type: 'EPI',
            hasPhoto: false,
            quantity: 5,
          },
        ],
        history: [],
      },
    },
    {
      body: {
        totals: {
          materials: 3,
          withCa: 2,
          caExpired: 1,
          caExpiring: 0,
          stock: 10,
          inCirculation: 4,
          lowStock: 1,
          replacementOverdue: 2,
          replacementSoon: 3,
          possessionCaExpired: 0,
          pending: 5,
          inTransit: 1,
        },
      },
    },
    { status: 201, body: { id: 12, message: 'Material salvo.' } },
    { body: { message: 'Movimento cancelado.' } },
  );
  const people = await searchEmployees(manager, 'ana');
  assert.deepEqual(people[0], {
    pk: 7,
    name: 'Ana',
    badge: undefined,
    role: 'Op',
    roleId: undefined,
    company: 'ACME',
    hasFace: true,
  });
  const record = await fetchEmployee(manager, 7);
  assert.equal(record.employee.roleId, 2);
  assert.deepEqual(record.profiles, [
    { roleId: undefined, materialId: 1, quantity: 1, exchangeDays: 180 },
  ]);
  assert.equal(record.holdings[0]!.ca, '123');
  const inventory = await fetchInventory(portal, '1');
  assert.deepEqual(inventory.items[0], {
    id: 1,
    code: 'M1',
    description: 'BOTINA',
    ca: '123',
    quantity: 5,
  });
  assert.deepEqual(await fetchDashboard(portal), {
    pending: 5,
    overdueExchanges: 2,
    upcomingExchanges: 3,
    expiredCa: 1,
    expiringCa: 0,
    inUseWithExpiredCa: 0,
    lowStock: 1,
    inCirculation: 4,
    inStock: 10,
  });
  await saveMaterial(manager, undefined, {
    description: 'LUVA',
    kind: 'EPI',
    ca: '999',
    exchangeDays: 30,
    minimumStock: 2,
    tracksStock: true,
    active: true,
    manualCa: true,
  });
  await cancelMovement(manager, 50, 'erro');
  assert.deepEqual(
    sent.map((call) => [call.method, call.path]),
    [
      ['GET', '/api/app/ppe/manager/employees?q=ana&managerId=3'],
      ['GET', '/api/app/ppe/manager/employees/7?managerId=3'],
      ['GET', '/api/ppe/inventory?warehouse=1'],
      ['GET', '/api/ppe/panel'],
      ['POST', '/api/app/ppe/manager/materials?managerId=3'],
      ['POST', '/api/app/ppe/manager/movements/50/cancel?managerId=3'],
    ],
  );
  assert.deepEqual(sent[4]!.body, {
    description: 'LUVA',
    type: 'EPI',
    caNumber: '999',
    replacementDays: 30,
    minimumStock: 2,
    controlsStock: true,
    active: true,
    caManual: true,
  });
  assert.deepEqual(sent[5]!.body, { reason: 'erro' });
});

test('disposal: fromEmployee goes to the API, false when absent (old queued items)', () => {
  const base = {
    type: MovementType.Disposal,
    personId: 5,
    warehouse: '1',
    items: [{ materialId: 7, quantity: 2, reasonId: 3 }],
  };
  assert.deepEqual(movementBodyToApi({ ...base, fromEmployee: true }), {
    type: 'DISPOSAL',
    personId: 5,
    warehouse: '1',
    items: [{ materialId: 7, quantity: 2, reasonId: 3 }],
    fromEmployee: true,
  });
  assert.equal(movementBodyToApi(base).fromEmployee, false);
  assert.equal(movementBodyToApi({ ...base, fromEmployee: false }).fromEmployee, false);
});
