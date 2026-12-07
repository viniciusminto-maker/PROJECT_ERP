/*
 * Crypto bridge: an invisible WebView with the system WebCrypto (native, fast) that runs the PBKDF2 requests of
 * services/crypto.ts. Mounted once in the root layout; call pbkdf2() from services/crypto anywhere.
 */
import { useEffect, useRef } from 'react';
import { StyleSheet, View } from 'react-native';
import { WebView, useWebViewBridge } from '@/hooks/useWebViewBridge';
import {
  resolveCryptoReply,
  setCryptoTransport,
  type Pbkdf2Reply,
  type Pbkdf2Request,
} from '@/services/crypto';

const PAGE = `<!doctype html><html><head><meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'"></head><body><script>
function toHex(b){ return Array.from(new Uint8Array(b), function(x){ return x.toString(16).padStart(2,'0'); }).join(''); }
function fromHex(h){ var u = new Uint8Array(h.length/2); for (var i = 0; i < u.length; i++) u[i] = parseInt(h.substr(i*2,2),16); return u; }
function fromBase64(s){ return Uint8Array.from(atob(s), function(c){ return c.charCodeAt(0); }); }
function toBase64(b){ return btoa(String.fromCharCode.apply(null, Array.from(new Uint8Array(b)))); }
window.__bridge = async function(m){
  try {
    var key = await crypto.subtle.importKey('raw', new TextEncoder().encode(m.password), 'PBKDF2', false, ['deriveBits']);
    var salt = m.saltFormat === 'base64' ? fromBase64(m.salt) : fromHex(m.salt);
    var bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', salt: salt, iterations: m.iterations, hash: 'SHA-256' }, key, 256);
    window.ReactNativeWebView.postMessage(JSON.stringify({ id: m.id, ok: true, value: m.output === 'base64' ? toBase64(bits) : toHex(bits) }));
  } catch(e) { window.ReactNativeWebView.postMessage(JSON.stringify({ id: m.id, ok: false, error: String(e && e.message || e) })); }
};
window.ReactNativeWebView.postMessage(JSON.stringify({ ready: true }));
</script></body></html>`;

export function Bridge() {
  const transport = useRef<((request: Pbkdf2Request) => void) | null>(null);
  const { ref, post, onMessage } = useWebViewBridge<Pbkdf2Reply & { ready?: boolean }>(
    '__bridge',
    (message) => {
      if (message.ready) setCryptoTransport(transport.current);
      else resolveCryptoReply(message);
    },
  );
  useEffect(() => {
    transport.current = (request) => post(request);
  }, [post]);
  useEffect(() => () => setCryptoTransport(null), []);
  return (
    <View style={styles.hidden} pointerEvents="none">
      <WebView
        ref={ref}
        source={{ html: PAGE, baseUrl: 'https://bridge.projecterp.local/' }}
        originWhitelist={['*']}
        onMessage={onMessage}
        javaScriptEnabled
      />
    </View>
  );
}

const styles = StyleSheet.create({
  hidden: { width: 0, height: 0, position: 'absolute', opacity: 0 },
});
