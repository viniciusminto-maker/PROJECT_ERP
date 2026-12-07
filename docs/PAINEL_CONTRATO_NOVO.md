# Painel web no contrato novo da API (ml-7 etapa 3, PE-16)

Contratos: `docs/contrato/*.md` (regras gerais em `calendars.md` e `auth.md`). Planilhas (`spreadsheets.md`), Maya
(`ai.md`) e log (`log.md`) também já estão no contrato novo.

## Base comum

- `web/src/service/api.ts`: cabeçalho `X-Client: panel` (era `X-Cliente: painel`) em toda chamada e no refresh;
  `ApiError` com `status`, `code`, `details`, `errors` e `data`; a mensagem sai de `message` (reserva: `error` das rotas
  legadas); 204 vira `{}`. Teste: `web/src/service/api.test.ts`.
- Tipos das respostas em inglês, espelhando os DTOs. Onde o modelo da tela em PT é muito espalhado (formulário de
  pessoa, tratamento, fechamento, relatórios), um mapper converte DTO → modelo da tela e monta os corpos:
  `utils/persons/rules.ts`, `utils/timesheet/mapper.ts`, `utils/closure/mapper.ts`, `utils/reports/mapper.ts`,
  `utils/dashboards/data.ts`. As outras telas leem os campos novos direto.
- Decisões de erro por código: `MFA_CODE_REQUIRED` (login), `FACE_DUPLICATED` (rosto), `CONFIRMATION_REQUIRED` +
  `details` (jornada), `details.field = "dualLink"` (CPF), `SKIP_NOT_CONFIRMED` + `details {from,to,days}`
  (fechamento, reenvio com `confirmSkip`), `INVALID_FIELDS`/`details.fields` (destaque de campos dos cadastros),
  404 `NOT_FOUND` (bases só na administração).

## Chamadas por arquivo (antiga → nova)

Quando só o método e a rota são citados, a rota não mudou e mudaram só campos/parâmetros.

### Sessão, conta e início
- `hooks/useSession.tsx`: GET `/api/auth/me` (campos `username`, `companyName`, `manageUsers`, `passwordExpired`,
  `companyIds`, `tenants`); GET `/api/auth/mfa` (`enabled`, `required`); POST `/api/auth/login`
  (`username`, `password`, `code`); POST `/api/auth/logout` (204); POST `/api/auth/tenant` → `/api/auth/switchTenant`.
- `components/account/Account.tsx`: POST `/api/auth/password` → `/api/auth/changePassword` (`currentPassword`,
  `newPassword`); GET `/api/auth/mfa`; POST `/api/auth/mfa/start` (`password` → `secret`, `uri`); POST
  `/api/auth/mfa/activate` (`code`); POST `/api/auth/mfa/disable` (`password`, `code`).
- `components/home/Home.tsx`, `app/Layout.tsx`: GET `/api/solicitations?status=PENDENTE&q=` →
  `?status=PENDING&search=` (`pending`); GET `/api/persons?status=ativos&face=sem` → `?status=active&face=without`;
  GET `/api/devices` (array, `active`).

### Pessoas (`components/persons`)
- `Persons.tsx`: GET `/api/persons?status=todos|ativos|desligados&face=com|sem&sort=nome|cracha|…` →
  `?status=all|active|dismissed&face=with|without&sort=name|badge|cpf|company|department|jobTitle|admissionDate|dismissed|face`;
  GET `/api/persons/{id}/image?w=`.
- `usePerson.ts`: GET `/api/lookups`; GET `/api/registrations/rosters` (array); GET/PUT `/api/persons/{id}`; POST
  `/api/persons` (201); GET `/api/persons/suggestions`; GET `/api/persons/cpf-links?cpf=&pk=` →
  `/api/persons/cpfLinks?cpf=&personId=`.
- `NewItem.tsx`: POST `/api/lookups/{departamentos|centroscusto|cargos|calendarios|localizacoes}` →
  `/api/lookups/{departments|costCenters|jobTitles|calendars|locations}`.
- `personComplements.ts`: POST/DELETE `/api/persons/{id}/face` (`forcar` → `force`); PUT `/api/persons/{id}/workday`.
- `useWorkday.ts`, `Workday.tsx`: GET/POST `/api/persons/{id}/workday`; PUT/DELETE `/api/persons/{id}/workday/{id}`
  (`confirmar=1` → `confirm=true`).
- `useSituations.ts`: GET/POST `/api/persons/{id}/situations`; PUT/DELETE `/api/persons/{id}/situations/{id}`.
- `Tolerance.tsx`: GET/POST `/api/registrations/tolerances/{atrasos|hextra}` → `/{late|overtime}`.
- `PersonManagers.tsx`: GET `/api/persons/{id}/people-manager` → `/peopleManager`; POST `…/people-manager` → PUT
  `…/peopleManager`; GET/POST `/api/ppe/managers/{personId}` (`gestor` → `manager`).
- `useAppMessages.ts`: GET/POST `/api/persons/{id}/messages` (201); DELETE `/api/persons/messages/{id}` (204).
- `useTeacherLessons.ts`, `TeacherLessons.tsx`: GET `/api/registrations/class-hours` → `/classHours`; GET/POST/DELETE
  `/api/persons/{id}/classes?de=&ate=` → `?from=&until=`.
- `useVirtualFence.ts`: GET/POST/DELETE `/api/persons/{id}/geofence` (`radius`, `name`, `active`).

### Cadastros (`components/registrations`)
- `shared.tsx`: GET `/api/registrations/events` (array); GET `/api/registrations/used-by/{empresa|horario|escala|parametro}/{id}` →
  `/api/registrations/usedBy/{company|schedule|roster|parameter}/{id}`.
- Calendários (`Calendars.tsx`, `useCalendarEditor.ts`, `CalendarDialogs.tsx`): GET/POST `/api/registrations/calendars`;
  GET/PUT `/api/registrations/calendars/{id}`; GET `…/calendars/cities?q=`; GET
  `…/calendars/suggestions?cidade=&carnaval=1` → `?cityId=&carnival=true`; GET `/api/routines/persons?calendario=` →
  `?calendarId=`; POST `/api/routines/recalculate` (`dates`, `employeeIds`, `calendarId`).
- Justificativas (`useJustifications.ts`, `Justifications.tsx`): `/api/justifications/{marcacao|abono}[/{id}]` →
  `/api/justifications/{punch|allowance}[/{id}]` (GET/POST/PUT/DELETE).
- Empresas (`Companies.tsx`, `useCompanyEditor.ts`, `EditCompany.tsx`): GET/POST `/api/registrations/companies`;
  GET/PUT/DELETE `/api/registrations/companies/{id}`; GET `…/companies/{id}/logo` (apagar logo: `removeLogo: true`).
- Horários (`Schedules.tsx`, `useScheduleEditor.ts`, `EditSchedule.tsx`): GET/POST `/api/registrations/schedules`;
  GET/PUT/DELETE `/api/registrations/schedules/{id}`.
- Parâmetros (`useParameters.ts`, `useParameterEditor.ts`, `ParameterEditor.tsx`, `useParameterWizard.ts`): GET/POST
  `/api/registrations/parameters`; GET/PUT/DELETE `…/parameters/{id}`; GET/PUT `…/parameters/{id}/simple`; POST
  `…/parameters/simple`; GET `/api/registrations/overtime-tables[/{id}]` → `/api/registrations/overtimeTables[/{id}]`.
- Eventos (`Events.tsx`, `useEventEditor.ts`, `EditEvent.tsx`, `EditSummary.tsx`):
  `/api/registrations/event-registrations[/{id}]` → `/api/registrations/eventRegistrations[/{id}]`; GET/POST
  `/api/registrations/summaries`.
- Horas-aula e professores (`ClassHours.tsx`, `useClassHourEditor.ts`, `EditClassHour.tsx`, `useTeachers.ts`,
  `Teachers.tsx`): `/api/registrations/class-hours[/{id}|/{id}/teachers|/persons]` → `/api/registrations/classHours[…]`;
  POST `/api/persons/{id}/classes`; DELETE `/api/persons/{id}/classes?de=&ate=&horaAula=` → `?from=&until=&classHourId=`.
- Escalas (`Rosters.tsx`, `useRosterEditor.ts`, `EditRoster.tsx`): GET/POST `/api/registrations/rosters`;
  GET/PUT/DELETE `…/rosters/{id}`; GET `/api/registrations/schedules`.

### Tratamento de ponto (`components/timesheet`)
- `useTimesheetData.ts`: GET `/api/timesheet/employees` (array); GET `/api/timesheet/options`; GET
  `/api/timesheet/grid?pk=&ini=&fim=&desconsideradas=` → `?employeeId=&start=&end=&showDisregarded=`; POST
  `/api/justifications/marcacao` → `/api/justifications/punch`.
- `useTimesheet.ts`, `FixPunch.tsx`: GET `/api/timesheet/suggestions?pk=&ini=&fim=` → `?employeeId=&start=&end=`; POST
  `/api/timesheet/suggestions/approve`; POST `/api/timesheet/calculate`; POST
  `/api/timesheet/punches/{id}/{desconsiderar|restaurar|excluir}` → `/{disregard|restore|delete}`; POST
  `/api/timesheet/punches`, `/punches/batch`; POST `/api/timesheet/days/{atividade|horario|parametro}` →
  `/{activity|schedule|parameter}`.
- `DayDialogs.tsx`, `Allowance.tsx`: POST `/api/timesheet/days/{field}`, `/posting`, `/restore`, `/allowance`.
- `OnCall.tsx`: `/api/timesheet/on-call[?pk=&ini=&fim=]` → `/api/timesheet/onCall[?employeeId=&start=&end=]`; POST
  `/api/timesheet/on-call/delete` → `/api/timesheet/onCall/delete`.

### Fechamento (`components/closure`)
- `useClosure.tsx`, `CloseDialog.tsx`: GET `/api/closure/companies`; GET `/api/closure/job/{id}`; POST
  `/api/closure/close`, `/period`, `/open`, `/revert`; GET `/api/closure/hour-bank?empresa=` → `/api/closure/hourBank?companyId=`.
- `useHistory.tsx`: GET `/api/closure/history?empresa=` → `?companyId=`; POST `/api/closure/reopen`.
- `UndoDialog.tsx`: POST `/api/closure/undo-settlement` → `/api/closure/undoSettlement`.
- `OverduePeriodNotice.tsx`: POST `/api/closure/auto`.

### Relatórios (`components/reports`)
- `useReport.ts`: GET `/api/reports/filters`; GET `/api/registrations/events`; POST `/api/reports/time-card` →
  `/api/reports/timeCard`; POST `/api/reports/hour-bank` → `/api/reports/hourBank`; POST `/api/reports/closure`,
  `/occurrences`, `/totals`.

### Solicitações, Bater ponto e Fiscal
- `requests/useRequests.ts`: GET `/api/solicitations?status=PENDENTE|…|TODAS&q=` →
  `?status=PENDING|APPROVED|REJECTED|CANCELLED|ALL&search=`; GET `/api/timesheet/options`.
- `requests/useRequestCard.ts`: GET `/api/solicitations/{id}/photo`; POST `/api/solicitations/{id}/approve`, `/reject`.
- `clocking/useClockIn.ts`: POST `/api/clocking/recognize`; GET `/api/persons/{id}/image`; POST
  `/api/clocking/register` (`employeeId`, `source`, `face`).
- `clocking/ClockInSummary.tsx`: GET `/api/clocking/days?pk=&dias=8` → `?employeeId=&days=8`.
- `clocking/RepReceipt.tsx`: GET `/api/app/receipt?pk=&nsr=&serie=` → `?employeeId=&nsr=&serial=`.
- `fiscal/useFiscal.ts`, `FiscalParts.tsx`: GET `/api/reports/filters`; GET `/api/fiscal/reps`; GET
  `/api/fiscal/certificate`; POST `/api/fiscal/config`, `/aej`, `/afd`.

### Rotinas e folha (`components/routines`)
- `shared.tsx`: GET `/api/routines/job/{id}`. `data.ts`: GET `/api/closure/companies`, `/api/timesheet/options`.
- `Recalculation.tsx`, `useCleanup.ts`: POST `/api/routines/recalculate`, `/cleanup`; GET
  `/api/routines/persons?empresa=` → `?companyId=`.
- `useImportAfd.ts`: POST `/api/routines/afd/import`.
- `useDaily.ts`: GET `/api/routines/daily?empresa=&dia=` → `?companyId=&day=`; POST `/api/timesheet/punches`,
  `/punches/{id}/{disregard|restore|delete}`, `/calculate`, `/allowance`.
- `AllowanceSchedule.tsx`, `useEditAllowanceSchedule.ts`: `/api/routines/allowance-schedules[/{id}]` →
  `/api/routines/allowanceSchedules[/{id}]` (GET/POST/DELETE); GET `/api/routines/persons`; POST `/api/routines/recalculate`.
- `usePayroll.ts`: POST `/api/routines/payroll` (`referenceDate`, `companyId`, `format`, `idField` payrollCode|badge…).
- `Maintenance.tsx`, `useMaintenanceNew.ts`, `MaintenanceHistory.tsx`: GET `/api/routines/maintenance/options`; GET
  `/api/lookups`, `/api/registrations/rosters`, `/api/justifications`; GET
  `/api/routines/maintenance/persons?empresa=&departamento=&cargo=&centro=&horario=&escala=&parametro=&situacao=&q=&lote=` →
  `?companyId=&departmentId=&jobTitleId=&costCenterId=&scheduleId=&rosterId=&parameterId=&status=&q=&batchId=`; POST
  `…/maintenance/apply`; GET/POST `…/maintenance/batches`; DELETE `…/batches/{id}`; GET `…/history[/{sequence}]`; POST
  `…/undo/{sequence}`.
- `useCollective.ts`, `CollectiveActionDialog.tsx`: GET `/api/reports/filters`; POST `/api/timesheet/collective/pending`;
  GET `/api/timesheet/suggestions?employeeId=&start=&end=`; POST `/suggestions/approve`, `/allowance`, `/posting`; POST
  `/api/timesheet/days/atividade` → `/api/timesheet/days/activity`.
- `GenerateFaces.tsx`: GET `/api/persons?status=todos&face=sem` → `?status=all&face=without`; GET
  `/api/persons/{id}/image`; POST `/api/persons/{id}/face`.

### Bases de clientes e importação (`components/tenants`)
- `useTenantsScreen.ts`, `Tenants.tsx`: GET `/api/admin/tenants`, `/count`, `/cancellations`, `/activations`.
- `CancelTenant.tsx`, `ActivateTenant.tsx`: POST `/api/admin/tenants/{id}/cancel`, `/activate`.
- `Trash.tsx`: GET `/api/admin/tenants/activations/{id}/attachment`.
- `NewUser.tsx`: GET `/api/admin/tenants/{id}/companies`; POST `/api/users`.
- `useNewTenant.tsx`: POST `/api/admin/tenants` (202); GET `/api/admin/tenants/job/{id}` → `/api/admin/tenants/jobs/{id}`.
- `useOrigins.ts`: GET `/api/admin/import/sources?servidor=` → `?server=`.
- `useImportSaturno.tsx`: GET `/api/admin/import/{tenant}/defaults`; POST `/api/admin/import/registration`.

### EPI (`components/ppe`)
- Materiais (`Registrations.tsx`, `useEditMaterial.ts`, `usePhoto.ts`, `useProfiles.ts`): GET
  `/api/ppe/materials?todos=1` → `?all=true`; GET/PUT `/api/ppe/materials/{id}`; POST `/api/ppe/materials`; GET/POST
  `/api/ppe/materials/{id}/photo`; GET `/api/ppe/ca/{caNumber}`; GET `/api/ppe/job-titles` → `/api/ppe/jobTitles`.
- Perfis (`useProfiles.ts`, `useEditProfile.ts`): GET/POST `/api/ppe/profiles` (`cargos` → `jobTitleIds`).
- Configuração (`usePpeConfig.ts`, `useSupportData.ts`, `StockSettings.tsx`): GET `/api/ppe/managers`, `/api/ppe/support`;
  POST `/api/ppe/params`, `/api/ppe/warehouse`.
- Entrega (`useWorkerSearch.ts`, `useDeliver.ts`, `useDeliveryPerson.ts`, `useDeliverItems.ts`, `DeliverItems.tsx`,
  `useRegister.tsx`, `ChooseStock.tsx`): GET `/api/ppe/employees?q=`, `/api/ppe/employees/{personId}`; POST
  `/api/clocking/recognize` (`busca` → `search`); POST `/api/ppe/movements`; GET `/api/ppe/movements/{id}`; POST
  `…/movements/{id}/complete`, `/cancel` (`motivo` → `reason`).
- Movimentos (`useMovements.ts`, `Movements.tsx`, `files.ts`): GET `/api/ppe/movements?status=&tipo=&de=&ate=&q=` →
  `?status=&type=&from=&to=&q=`; POST `/api/ppe/movements/terms` (`formato` → `format`); GET `…/movements/{id}/term`.
- Estoque e inventário (`useStock.ts`, `StockDialogs.tsx`, `useInventory.ts`): GET `/api/ppe/stock?almox=` →
  `?warehouse=`; POST `/api/ppe/stock/entry`; GET `/api/ppe/inventory?almox=` → `?warehouse=`; POST `/api/ppe/inventory`;
  GET `/api/ppe/inventory/{id}/term`.
- Painel e relatórios (`usePpeDashboard.ts`, `useDownloadReport.ts`): GET `/api/ppe/panel`; GET
  `/api/ppe/report/{painel|estoque|movimentos}?formato&almox&escopo&almoxes&de&ate&tipo&status&q` →
  `/api/ppe/report/{panel|stock|movements}?format&warehouse&scope&warehouses&from&to&movementType&status&q`.

### Painel gerencial e NR-1 (`components/dashboards`)
- `useDashboard.ts`: GET `/api/reports/filters`; GET `/api/dashboard/data?ini=&fim=` → `?startDate=&endDate=`.
- `useNr1.ts`: GET `/api/nr1/data?ini&fim&janela&empresa&departamento&cargo&pessoa` →
  `?from&to&window&companyId&departmentId&jobTitleId&personId`.
- `Nr1History.tsx`: GET `/api/nr1/person?pk&ini&fim&janela` → `?personId&from&to&window`.
- `Nr1SummaryKey.tsx`, `Nr1Acknowledgment.tsx`: GET `/api/nr1/companies`, `/api/nr1/term`.
- `Nr1Keys.tsx`: GET `/api/nr1/keys` (array); PUT `/api/nr1/keys/{base}/{empresa|todas}` → `/api/nr1/keys/{tenant}/{company|all}`.

### Documentos (`components/documents`)
- `DocDashboard.tsx`: GET `/api/documents/panel`. `DocList.tsx`: GET `/api/documents` (array).
- `DocDetail.tsx`: GET/DELETE `/api/documents/{id}` (204); POST `/api/documents/{id}/delete` (`titulo` → `title`);
  GET `/api/documents/{id}/original`.
- `DocParts.tsx`, `files.ts`: GET `/api/documents/signatures/{id}/{foto|arquivo}` → `/{photo|file}`.
- `StepContent.tsx`: POST `/api/documents/convert` (`nome` → `fileName`). `StepPersons.tsx`: GET `/api/documents/persons`.
- `usePublishDocument.ts`: POST `/api/documents` (201; `title`, `description`, `personIds`, `position{page,html}`, `fileName`).
- `useDocSearch.ts`: GET `/api/documents/filters`; GET
  `/api/documents/search?pessoa&empresa&departamento&cargo&documento&status&origem&de&ate` →
  `?person&companyId&departmentId&jobTitleId&document&status(signed|pending)&source(manual|closure)&from&to`; POST
  `/api/documents/batch` (`signatureIds|filter`, `includePending`).

### Locais, usuários e aparelhos
- `locations/useLocations.ts`: GET `/api/locations/filters`; GET
  `/api/locations/employees?de&ate&q&empresa&departamento&fora=1` → `?from&until&q&companyId&departmentId&outside=true`;
  GET `/api/locations/person/{id}?de&ate` → `?from&until`; GET `/api/locations/inconsistencies.csv` (filtros novos;
  cabeçalho `X-Linhas` → `X-Lines`).
- `users/useUsers.ts`: GET/POST `/api/users` (201); PUT/DELETE `/api/users/{id}` (204); POST `/api/users/{id}/reactivate`;
  GET `/api/registrations/companies`.
- `users/NewPassword.tsx`: POST `/api/users/{id}/new-password` → `/api/users/{id}/newPassword` (`password`, `myPassword`).
- `devices/Devices.tsx`: GET/POST `/api/devices` (201); DELETE `/api/devices/{id}` (204); POST `/api/devices/{id}/qr`,
  `/reactivate`; GET `/api/registrations/companies`.
- `logs/Logs.tsx`: GET `/api/persons?status=all`; GET `/api/log`, `/api/log/csv`, `/api/log/system`,
  `/api/log/system/csv` com `from`, `to`, `module`, `action`, `user`, `personId`, `q`, `page` / `type`, `table`,
  `observation`, `login`, `ip`, `user`, `id` (`utils/changeLog/params.ts`); itens `at`, `user`, `module`, `action`,
  `route`, `personId`, `personName`, `badge`, `changes`, `data` e `at`, `type`, `table`, `observation`.
- `spreadsheets/Spreadsheets.tsx`: GET `/api/spreadsheets` (array `key`, `title`, `group`, `about`, `imports`,
  `columns`); GET `/api/spreadsheets/{key}/template|export`; POST `/api/spreadsheets/{key}/import` `{ file, checkOnly }`
  → `{ checkOnly, rows[{row,key,action,message}], created, updated, errors, total, message }` (`utils/spreadsheets/rows.ts`).
- `ai/useMaya.ts`: GET `/api/ai/status` (`ready`, `disabled`, `warning`); POST `/api/ai/chat` `{ screen, origin,
  messages }` com eventos `text`/`clear`/`step`/`end`/`error` (`value`, `answer`, `actions`, `message`); as ações
  `navigate`/`confirm` viram as da conversa em `utils/ai/maya.ts` (`fromServer`); a ação confirmada lê `message`.
