/*
 * PDF viewer in the app (pdf.js of app 2.x in a WebView, no network): pages one below the other, finger scrolling,
 * + / − to zoom, and the mark of where the signature goes (documents). Also saveFile() to save/share.
 */
import { useCallback, useEffect, useRef, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { Asset } from 'expo-asset';
import { File, Paths } from 'expo-file-system';
import * as Sharing from 'expo-sharing';
import type { SignatureMark } from '@/api/documents';
import { colors } from '@/components/base';
import { WebView, useWebViewBridge } from '@/hooks/useWebViewBridge';
import { errorMessage } from '@/utils/errors';

export type { SignatureMark };

/** longest file name kept when saving */
const FILE_NAME_MAX = 80;

let code: Promise<{ pdf: string; worker: string }> | null = null;
async function text(module: number): Promise<string> {
  const asset = Asset.fromModule(module);
  await asset.downloadAsync();
  if (!asset.localUri) throw new Error('leitor de PDF não encontrado');
  return new File(asset.localUri).text();
}
function loadPdfJs() {
  if (!code) {
    const loading = Promise.all([
      text(require('../../assets/pdf/pdf.min.txt')),
      text(require('../../assets/pdf/pdf.worker.min.txt')),
    ]).then(([pdf, worker]) => ({ pdf, worker }));
    loading.catch(() => {
      code = null;
    });
    code = loading;
  }
  return code;
}

const PAGE = `<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline' 'unsafe-eval' blob:; worker-src blob:; style-src 'unsafe-inline'; img-src blob: data:; connect-src 'none'">
<style>body{margin:0;background:#E2E8F0;font-family:sans-serif}.page{position:relative;margin:10px auto;background:#fff;box-shadow:0 1px 4px rgba(0,0,0,.2)}
canvas{width:100%;display:block}.mark{position:absolute;border:2px dashed #2563EB;background:rgba(37,99,235,.08);color:#2563EB;font-weight:700;display:flex;align-items:center;justify-content:center;font-size:12px}</style>
</head><body><div id="c"></div><script>
var send = function(message){ window.ReactNativeWebView.postMessage(JSON.stringify(message)); };
window.__pdf = async function(message){
  try {
    if (!window.__workerUrl){ window.__workerUrl = URL.createObjectURL(new Blob([message.worker || ''], { type: 'text/javascript' })); }
    if (message.worker) pdfjsLib.GlobalWorkerOptions.workerSrc = window.__workerUrl;
    var data = Uint8Array.from(atob(message.base64), function(char){ return char.charCodeAt(0); });
    var pdf = await pdfjsLib.getDocument({ data: data }).promise, container = document.getElementById('c'); container.innerHTML = '';
    var width = Math.round((document.body.clientWidth - 20) * (message.zoom || 1)), markPage = message.mark ? (message.mark.page > 0 ? Math.min(message.mark.page, pdf.numPages) : pdf.numPages) : 0;
    for (var i = 1; i <= pdf.numPages; i++){
      var page = await pdf.getPage(i), baseViewport = page.getViewport({ scale: 1 }), viewport = page.getViewport({ scale: width * Math.min(2, window.devicePixelRatio || 1) / baseViewport.width });
      var pageBox = document.createElement('div'); pageBox.className = 'page'; pageBox.style.width = width + 'px';
      var canvas = document.createElement('canvas'); canvas.width = viewport.width; canvas.height = viewport.height; pageBox.appendChild(canvas); container.appendChild(pageBox);
      await page.render({ canvasContext: canvas.getContext('2d'), viewport: viewport }).promise;
      if (i === markPage){ var mark = document.createElement('div'); mark.className = 'mark'; mark.style.left = message.mark.x*100+'%'; mark.style.top = message.mark.y*100+'%'; mark.style.width = message.mark.w*100+'%'; mark.style.height = message.mark.h*100+'%'; mark.textContent = '✍ Sua assinatura'; pageBox.appendChild(mark); }
    }
    send({ ok: true, pages: pdf.numPages });
  } catch(e) { send({ ok: false, error: String(e && e.message || e) }); }
};
send({ ready: true });
</script></body></html>`;

/** messages posted by the page */
interface PageMessage {
  ready?: boolean;
  ok?: boolean;
  error?: string;
}

export function PdfViewer({
  base64,
  zoom = 1,
  mark,
}: {
  base64: string;
  zoom?: number;
  mark?: SignatureMark | null;
}) {
  const [ready, setReady] = useState(false);
  const [state, setState] = useState<{ loading: boolean; error: string }>({
    loading: true,
    error: '',
  });
  const first = useRef(true);
  const { ref, post, inject, onMessage } = useWebViewBridge<PageMessage>('__pdf', (message) => {
    if (message.ready) setReady(true);
    else setState({ loading: false, error: message.ok ? '' : message.error || 'Não abriu o PDF' });
  });

  const draw = useCallback(async () => {
    try {
      const pdfJs = await loadPdfJs();
      if (first.current) {
        inject(pdfJs.pdf);
        first.current = false;
      }
      post({ base64, zoom, mark: mark ?? null, worker: pdfJs.worker });
    } catch (error) {
      setState({ loading: false, error: errorMessage(error) });
    }
  }, [base64, zoom, mark, inject, post]);

  useEffect(() => {
    if (!ready) return;
    const timer = setTimeout(draw, 0);
    return () => clearTimeout(timer);
  }, [ready, draw]);

  return (
    <View style={styles.grow}>
      <WebView
        ref={ref}
        source={{ html: PAGE, baseUrl: 'https://pdf.projecterp.local/' }}
        originWhitelist={['*']}
        onMessage={onMessage}
        javaScriptEnabled
        style={styles.web}
      />
      {state.loading || state.error ? (
        <View style={styles.cover}>
          {state.loading ? <ActivityIndicator color={colors.primary} /> : null}
          <Text style={state.error ? styles.errorText : styles.loadingText}>
            {state.error ? 'Não abriu o PDF: ' + state.error : 'Abrindo o PDF…'}
          </Text>
        </View>
      ) : null}
    </View>
  );
}

/** writes to the cache and opens the system "share" sheet (WhatsApp, Drive, Files, e-mail…) */
export async function saveFile(
  content: string,
  name: string,
  options: { base64?: boolean; mime?: string } = {},
): Promise<void> {
  const clean =
    name
      .replace(/[\\/:*?"<>|]+/g, ' ')
      .trim()
      .slice(0, FILE_NAME_MAX) || 'arquivo';
  const file = new File(Paths.cache, clean);
  file.create({ overwrite: true });
  await file.write(content, options.base64 === false ? {} : { encoding: 'base64' });
  if (!(await Sharing.isAvailableAsync()))
    throw new Error('Compartilhar não está disponível neste aparelho');
  await Sharing.shareAsync(file.uri, {
    mimeType: options.mime ?? 'application/pdf',
    dialogTitle: 'Salvar ou compartilhar',
  });
}

const styles = StyleSheet.create({
  grow: { flex: 1 },
  web: { backgroundColor: '#E2E8F0' },
  errorText: { color: colors.red },
  loadingText: { color: colors.muted },
  cover: {
    ...StyleSheet.absoluteFill,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: '#E2E8F0',
    padding: 24,
  },
});
