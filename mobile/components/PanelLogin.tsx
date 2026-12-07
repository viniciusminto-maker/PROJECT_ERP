/* Panel login form (user, password and, when the user has an authenticator, the 6-digit code) */
import { errorMessage } from '@/utils/errors';
import { useState } from 'react';
import { Text, TextInput } from 'react-native';
import { isMfaCode } from '@/api/auth';
import { RequestError } from '@/api/request';
import { SignInResult } from '@/types/signIn';
import { Notice, Button, Card, colors, shared, NoticeType } from './base';

export type SignIn = (user: string, password: string, code?: string) => Promise<SignInResult>;

/** the refusal is about the authenticator code: by the API code; servers that send no code, by the message text */
const isMfaRefusal = (error: unknown): boolean =>
  error instanceof RequestError && error.code
    ? isMfaCode(error.code)
    : errorMessage(error).includes('autenticador');

export function PanelLogin({
  title,
  hint,
  onSignIn,
}: {
  title: string;
  hint: string;
  onSignIn: SignIn;
}) {
  const [user, setUser] = useState('');
  const [password, setPassword] = useState('');
  const [code, setCode] = useState('');
  const [needsCode, setNeedsCode] = useState(false);
  const [msg, setMsg] = useState('');
  /** the notice is the authenticator prompt (info), not an error */
  const [mfaPrompt, setMfaPrompt] = useState(false);
  const [busy, setBusy] = useState(false);

  async function signIn() {
    if (!user.trim() || !password) {
      setMfaPrompt(false);
      return setMsg('Informe usuário e senha.');
    }
    setMsg('');
    setBusy(true);
    try {
      const result = await onSignIn(user, password, needsCode ? code : undefined);
      if (result === SignInResult.Mfa) {
        setNeedsCode(true);
        setMfaPrompt(true);
        setMsg('Este usuário usa o aplicativo autenticador: digite o código de 6 dígitos.');
      } else setPassword('');
    } catch (error) {
      setMfaPrompt(needsCode && isMfaRefusal(error));
      setMsg(errorMessage(error));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Card style={{ gap: 10 }}>
      <Text style={{ fontSize: 17, fontWeight: '800', color: colors.title }}>{title}</Text>
      <TextInput
        style={shared.field}
        placeholder="Usuário"
        value={user}
        onChangeText={setUser}
        autoCapitalize="none"
        autoCorrect={false}
        autoComplete="username"
      />
      <TextInput
        style={shared.field}
        placeholder="Senha"
        value={password}
        onChangeText={setPassword}
        secureTextEntry
        autoComplete="current-password"
        onSubmitEditing={signIn}
      />
      {needsCode ? (
        <TextInput
          style={shared.field}
          placeholder="Código do autenticador"
          value={code}
          onChangeText={setCode}
          keyboardType="number-pad"
          maxLength={6}
        />
      ) : null}
      <Notice text={msg} type={mfaPrompt ? NoticeType.Info : NoticeType.Error} />
      <Button title="Entrar" featherIcon="key" onPress={signIn} busy={busy} />
      <Text style={shared.sub}>{hint}</Text>
    </Card>
  );
}
