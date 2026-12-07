/*
 * App 2.x actions that open sheets: "Este aparelho" (⋮), "Mais opções", employment choice, admin password and
 * confirmations. The texts are the same as in the old app.
 */
import { MetaKey } from '@/storage/keys';
import { Mode } from '@/types/device';
import { errorMessage } from '@/utils/errors';
import {
  employmentLabel,
  employmentSubtitle,
  employmentTitle,
  formatCnpj,
} from '@/utils/employment';
import { PairingReason } from '@/constants/routes';
import { ADMIN_LOGIN_TIMEOUT_MS } from '@/constants/timeouts';
import { router } from 'expo-router';
import { login, logout, type LoginAnswer, type LoginCredentials } from '@/api/auth';
import { RequestError } from '@/api/request';
import type { Person, Employment } from '@/services/recognition';
import { readMeta, pendingPunches } from '@/storage/database';
import { verifyOffline, storeVerifier, VerifierScope } from '@/storage/localPassword';
import { openSheet, CANCEL_BUTTON, CLOSE_BUTTON } from '@/components/Sheet';
import { toast } from '@/components/Toast';
import type { useApp } from './AppContext';
import { HTTP_SERVER_ERROR, HTTP_UNAUTHORIZED } from '@/constants/http';

type App = ReturnType<typeof useApp>;

/** options of the "Este aparelho" and "Mais opções" sheets */
const MenuOption = {
  Sync: 'sync',
  Faces: 'faces',
  SwitchEmployment: 'switchEmployment',
  Kiosk: 'kiosk',
  SignOut: 'signOut',
  Disconnect: 'disconnect',
  Warehouse: 'warehouse',
  DeviceMenu: 'deviceMenu',
} as const;

/** more than one employment: the person picks one in a sheet (company, CNPJ, role, payroll). One only: returns it. */
export async function chooseEmployment(
  person: Person,
  current: string | undefined,
  title: string,
  sub?: string,
): Promise<Employment | null> {
  if (person.employments.length <= 1) return person.employments[0] ?? null;
  const choice = await openSheet({
    title,
    sub: sub || 'Você tem mais de um vínculo. Escolha em qual registrar.',
    options: person.employments.map((v, i) => ({
      v: v.pk,
      n: String(v.number || i + 1),
      title: employmentTitle(v),
      sub: [...(v.cnpj ? ['CNPJ ' + formatCnpj(v.cnpj)] : []), employmentSubtitle(v)],
      sel: v.pk === current,
      arrow: true,
    })),
    buttons: [CANCEL_BUTTON],
  });
  return choice.v ? (person.employments.find((x) => x.pk === choice.v) ?? null) : null;
}

/** confirm() of 2.x in a sheet: OK / Cancelar */
export async function confirm(title: string, text: string, ok = 'OK'): Promise<boolean> {
  const choice = await openSheet({
    title,
    sub: text,
    buttons: [{ v: 'ok', title: ok }, CANCEL_BUTTON],
  });
  return choice.v === 'ok';
}

/** digits of a CPF */
export const CPF_DIGITS = 11;

/**
 * CPF typed in a sheet (gate "Consultar pelo CPF" and the punch confirmation by CPF): its digits (fewer than
 * CPF_DIGITS when incomplete); null = cancelled.
 */
export async function askCpf(title: string, sub: string, okTitle: string): Promise<string | null> {
  const answer = await openSheet({
    title,
    sub,
    fields: [{ id: 'cpf', cpf: true, placeholder: '000.000.000-00' }],
    enter: 'ok',
    buttons: [{ v: 'ok', title: okTitle, icon: 'check' }, CANCEL_BUTTON],
  });
  if (answer.v !== 'ok') return null;
  return (answer.fields.cpf ?? '').replace(/\D/g, '').slice(-CPF_DIGITS);
}

/** authenticator code (MFA); null = cancelled */
async function askAuthenticatorCode(): Promise<string | null> {
  const answer = await openSheet({
    title: '🔐 Código do autenticador',
    sub: 'Este usuário usa o aplicativo autenticador: digite os 6 dígitos que aparecem nele.',
    fields: [{ id: 'code', numeric: true, max: 6 }],
    enter: 'ok',
    buttons: [{ v: 'ok', title: 'Confirmar', icon: 'check' }, CANCEL_BUTTON],
  });
  const code = (answer.fields.code ?? '').trim();
  return answer.v === 'ok' && code ? code : null;
}

/**
 * ADMIN PASSWORD = any active site user of THIS base. With internet the server checks it (the session opened for the
 * check is ended right away); without internet only the password of someone who already signed in on THIS device with
 * internet works (PBKDF2 verifier created by the device itself — the server sends no verifier).
 */
export async function adminPassword(app: App, action: string): Promise<boolean> {
  const form = await openSheet({
    title: '🔒 Senha de administrador',
    sub: `${action}: entre com um login do site desta base.`,
    fields: [
      { id: 'user', placeholder: 'Usuário' },
      { id: 'password', placeholder: 'Senha', secure: true },
    ],
    enter: 'ok',
    buttons: [{ v: 'ok', title: 'Confirmar', icon: 'check' }, CANCEL_BUTTON],
  });
  const user = (form.fields.user ?? '').trim();
  const password = form.fields.password ?? '';
  if (form.v !== 'ok' || !user || !password || !app.device) return false;
  const base = app.device.base;
  let sessionToken: string | null = null;
  try {
    const tenant = (await readMeta<string>(MetaKey.tenant).catch(() => '')) ?? '';
    const credentials: LoginCredentials = { user, password, tenantHint: tenant || '' };
    let answer: LoginAnswer | null;
    try {
      answer = await login(base, credentials, ADMIN_LOGIN_TIMEOUT_MS);
    } catch (error) {
      if (!(error instanceof RequestError)) throw error;
      answer = null;
    }
    if (answer && answer.status >= HTTP_SERVER_ERROR) answer = null; // server down: check on the device
    if (!answer) {
      await verifyOffline(VerifierScope.Admin, user, password);
      return true;
    }
    if (answer.status === HTTP_UNAUTHORIZED && answer.mfaRequired) {
      const code = await askAuthenticatorCode();
      if (!code) return false;
      answer = await login(base, { ...credentials, code }, ADMIN_LOGIN_TIMEOUT_MS);
    }
    if (!answer.ok || !answer.token) throw new Error(answer.error || 'Usuário ou senha inválidos');
    sessionToken = answer.token;
    if (tenant && answer.tenant && answer.tenant !== tenant)
      throw new Error('Este usuário é de outra base.');
    // so it can be checked without internet later
    await storeVerifier(VerifierScope.Admin, user, password).catch(() => {});
    return true;
  } catch (error) {
    toast(errorMessage(error), 'err');
    return false;
  } finally {
    logout(base, sessionToken);
  }
}

/** sync button (top of the camera and sheets): same toasts as 2.x */
export async function syncWithNotice(app: App): Promise<void> {
  toast('Sincronizando…', 'warn');
  const ok = await app.sync(true);
  if (!ok) return toast(app.syncError() || 'Sem conexão com o servidor', 'err');
  const count = app.countPeople();
  toast(
    count
      ? `Sincronizado: ${count} pessoa(s) no aparelho`
      : app.syncError() || 'Sincronizado, mas nenhum rosto veio do servidor',
    count ? 'ok' : 'err',
  );
}

/** "Este aparelho" (⋮ of the menu, mode tag and ⋮ of the camera) */
export async function deviceMenu(app: App): Promise<void> {
  const device = app.device;
  if (!device) return;
  const kiosk = device.mode === Mode.Kiosk;
  const current = app.employee;
  const choice = await openSheet({
    title: 'Este aparelho',
    sub: app.company,
    options: [
      { title: 'Servidor', sub: device.base, icon: 'server' },
      {
        v: MenuOption.Sync,
        title: 'Sincronizar agora',
        sub: 'Baixa as faces e envia os pontos pendentes',
        icon: 'sync',
      },
      {
        v: MenuOption.Faces,
        title: 'Cadastro de faces (gestor de pessoas)',
        sub: 'Cadastrar/editar fotos — entra pelo rosto de quem é gestor de pessoas',
        icon: 'face',
      },
      ...(current && current.person.employments.length > 1
        ? [
            {
              v: MenuOption.SwitchEmployment,
              title: 'Trocar vínculo',
              sub: employmentLabel(current.employment),
              icon: 'swap' as const,
            },
          ]
        : []),
      {
        v: MenuOption.Kiosk,
        title: `🔒 Modo quiosque: ${kiosk ? 'LIGADO' : 'desligado'}`,
        sub: kiosk
          ? 'Aparelho compartilhado: identifica quem chegar e libera quando a pessoa sai'
          : 'Ligue em tablet/celular fixo usado por todos',
        icon: 'face',
        sel: kiosk,
      },
      ...(current && !kiosk
        ? [
            {
              v: MenuOption.SignOut,
              title: '🔒 Sair',
              sub: `${current.person.name} — para outra pessoa usar`,
              icon: 'logout' as const,
              danger: true,
            },
          ]
        : []),
      {
        v: MenuOption.Disconnect,
        title: '🔒 Desconectar aparelho',
        sub: 'Apaga os dados locais e volta ao login',
        icon: 'server',
        danger: true,
      },
    ],
    buttons: [CLOSE_BUTTON],
  });
  if (choice.v === MenuOption.Sync) return syncWithNotice(app);
  if (choice.v === MenuOption.Faces) return void router.push('/hrFaces');
  if (choice.v === MenuOption.SwitchEmployment && current) {
    const employment = await chooseEmployment(
      current.person,
      current.employment.pk,
      'Trocar vínculo',
      'Os dados e marcações mostrados passam a ser deste vínculo.',
    );
    if (employment) app.chooseEmployment(employment);
    return;
  }
  if (choice.v === MenuOption.Kiosk) {
    const turnOn = !kiosk;
    const ok = await confirm(
      turnOn ? 'Ligar o MODO QUIOSQUE?' : 'Desligar o modo quiosque?',
      turnOn
        ? 'Aparelho compartilhado: reconhece qualquer pessoa, troca sozinho e desloga quando o rosto sai da câmera.'
        : 'Volta ao modo pessoal: a pessoa fica logada até tocar em Sair.',
    );
    if (
      !ok ||
      !(await adminPassword(app, turnOn ? 'Ligar o modo quiosque' : 'Voltar ao modo pessoal'))
    )
      return;
    await app.switchMode(turnOn ? Mode.Kiosk : Mode.Personal);
    toast(turnOn ? 'Modo quiosque ligado' : 'Modo pessoal ligado');
    return;
  }
  if (choice.v === MenuOption.SignOut && current) {
    if (!(await confirm('Sair', 'Sair da conta de ' + current.person.name + '?'))) return;
    if (!(await adminPassword(app, 'Sair da conta de ' + current.person.name))) return;
    app.signOut();
    toast('Você saiu', 'warn');
    return;
  }
  if (choice.v === MenuOption.Disconnect) {
    if (!(await adminPassword(app, 'Desconectar este aparelho'))) return;
    const pending = (await pendingPunches().catch(() => [])).length;
    const notice = pending
      ? `\n\nATENÇÃO: ${pending} ponto(s) ainda não foram enviados ao servidor e serão perdidos. Sincronize antes (conecte na rede).`
      : '';
    if (
      !(await confirm(
        'Desconectar',
        'Desconectar este aparelho? Será preciso ler o QR code de novo.' + notice,
      ))
    )
      return;
    await app.disconnect();
    router.replace({ pathname: '/pair', params: { reason: PairingReason.Disconnected } });
  }
}

/** MAIS OPÇÕES (start menu): edit photos (people manager's face, PE-13) and warehouse; the rest is in "Este aparelho" */
export async function moreOptions(app: App): Promise<void> {
  const choice = await openSheet({
    title: 'Mais opções',
    sub: 'Editar fotos: só o gestor de pessoas, pelo próprio rosto.',
    options: [
      {
        v: MenuOption.Faces,
        title: '🔒 Editar fotos (gestor de pessoas)',
        sub: 'Cadastrar, trocar ou remover fotos — pelo rosto de quem é gestor de pessoas',
        icon: 'face',
      },
      {
        v: MenuOption.Warehouse,
        title: '🔒 Almoxarifado (Materiais e EPIs)',
        sub: 'Requisições e entrega de EPI — com o login do site',
        icon: 'key',
      },
      {
        v: MenuOption.Sync,
        title: 'Sincronizar agora',
        sub: 'Baixa as faces e envia os pontos pendentes',
        icon: 'sync',
      },
      {
        v: MenuOption.DeviceMenu,
        title: 'Este aparelho',
        sub: 'Modo quiosque, trocar vínculo, sair, desconectar',
        icon: 'server',
      },
    ],
    buttons: [CLOSE_BUTTON],
  });
  if (choice.v === MenuOption.Faces) router.push('/hrFaces');
  if (choice.v === MenuOption.Warehouse) router.push('/warehouse');
  if (choice.v === MenuOption.Sync) await syncWithNotice(app);
  if (choice.v === MenuOption.DeviceMenu) await deviceMenu(app);
}
