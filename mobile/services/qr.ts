/*
 * Device QR (panel › Dispositivos): {"v":1,"base":"https://...","deviceToken":"dvc_..."}.
 * Also accepts the bare token or a link with the token, like app 2.x.
 */
export interface Pairing {
  base: string;
  token: string;
}

export function cleanBase(base: string): string {
  return String(base || '')
    .trim()
    .replace(/\/+$/, '')
    .replace(/\/api$/i, '');
}

export function readQrContent(txt: string): Pairing | null {
  const text = String(txt || '').trim();
  try {
    const parsed: unknown = JSON.parse(text);
    if (parsed && typeof parsed === 'object') {
      const object = parsed as Record<string, unknown>;
      const token = object.deviceToken ?? object.token;
      if (typeof token === 'string' && token) {
        const base =
          typeof object.base === 'string'
            ? object.base
            : typeof object.api === 'string'
              ? object.api
              : '';
        return { base: cleanBase(base), token };
      }
    }
  } catch {
    /* not JSON: look for the token in the text */
  }
  const match = /dvc_[a-f0-9]{16,}/i.exec(text);
  if (!match) return null;
  // link with the token: the server is what comes before "/api" (like app 2.x)
  const base = /^https?:\/\//i.test(text)
    ? cleanBase((text.split(/[?#]/)[0] ?? '').replace(/\/api.*$/i, ''))
    : '';
  return { base, token: match[0] };
}

/** what prevents connecting (null = can connect). The device token travels only encrypted: http is refused. */
export function pairingProblem(pairing: Pairing): string | null {
  if (!pairing.base) return 'Informe o endereço do servidor (o https do QR em Dispositivos).';
  if (!/^dvc_/i.test(pairing.token))
    return 'Token inválido: ele começa com "dvc_". Gere um em Dispositivos (QR) no painel.';
  if (/^http:\/\//i.test(pairing.base))
    return 'Endereço sem segurança (http). Use o endereço https do servidor (o do QR em Dispositivos).';
  if (!/^https:\/\//i.test(pairing.base)) return 'Endereço inválido: ele começa com https://';
  return null;
}
