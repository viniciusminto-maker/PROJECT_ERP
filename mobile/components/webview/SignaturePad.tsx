/*
 * Finger signature pad (canvas in a WebView, like app 2.x): 2.6 px stroke; returns a PNG data URL cropped to the
 * stroke with a 14 px margin. Used by documents and PPE terms.
 */
import { useState } from 'react';
import { Modal, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Notice, Button, colors, ButtonType } from '@/components/base';
import { WebView, useWebViewBridge } from '@/hooks/useWebViewBridge';

const PAGE = `<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'">
<style>html,body{margin:0;height:100%;background:#fff;touch-action:none;overflow:hidden}canvas{width:100%;height:100%;display:block}
.line{position:absolute;left:8%;right:8%;bottom:28%;border-bottom:1.5px dashed #cbd5e1;pointer-events:none}</style></head>
<body><div class="line"></div><canvas id="c"></canvas><script>
var canvas = document.getElementById('c'), dpr = window.devicePixelRatio || 1, context, last = null, strokes = 0;
function setup(){ canvas.width = canvas.clientWidth * dpr; canvas.height = canvas.clientHeight * dpr; context = canvas.getContext('2d'); context.setTransform(dpr,0,0,dpr,0,0); context.lineWidth = 2.6; context.lineCap = context.lineJoin = 'round'; context.strokeStyle = '#0f172a'; strokes = 0; }
setup();
function point(e){ var rect = canvas.getBoundingClientRect(); return { x: e.clientX - rect.left, y: e.clientY - rect.top }; }
canvas.onpointerdown = function(e){ canvas.setPointerCapture(e.pointerId); last = point(e); strokes++; context.beginPath(); context.arc(last.x, last.y, 1.3, 0, 7); context.fill(); };
canvas.onpointermove = function(e){ if (!last) return; var next = point(e); context.beginPath(); context.moveTo(last.x, last.y); context.lineTo(next.x, next.y); context.stroke(); last = next; };
canvas.onpointerup = canvas.onpointercancel = function(){ last = null; };
function crop(){
  var w = canvas.width, h = canvas.height, pixels = context.getImageData(0, 0, w, h).data, x0 = w, y0 = h, x1 = 0, y1 = 0;
  for (var y = 0; y < h; y += 2) for (var x = 0; x < w; x += 2) if (pixels[(y*w + x)*4 + 3] > 20){ if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; }
  if (x1 <= x0) return canvas.toDataURL('image/png');
  var margin = 14, cropped = document.createElement('canvas'); cropped.width = x1 - x0 + margin*2; cropped.height = y1 - y0 + margin*2;
  cropped.getContext('2d').drawImage(canvas, x0 - margin, y0 - margin, cropped.width, cropped.height, 0, 0, cropped.width, cropped.height);
  return cropped.toDataURL('image/png');
}
window.__signature = function(action){
  if (action === 'clear'){ context.clearRect(0, 0, canvas.width, canvas.height); strokes = 0; return; }
  window.ReactNativeWebView.postMessage(JSON.stringify(strokes ? { png: crop() } : { empty: true }));
};
</script></body></html>`;

/** messages posted by the page */
interface PageMessage {
  png?: string;
  empty?: boolean;
}

const PadAction = { Clear: 'clear', Done: 'done' } as const;

interface Props {
  open: boolean;
  title: string;
  sub?: string;
  button?: string;
  onClose: (png: string | null) => void;
}

export function SignaturePad({
  open,
  title,
  sub = 'Assine com o dedo no quadro',
  button = 'Continuar',
  onClose,
}: Props) {
  const [message, setMessage] = useState('');
  const { ref, post, onMessage } = useWebViewBridge<PageMessage>('__signature', (page) => {
    if (page.empty) return setMessage('Faça a sua assinatura no quadro.');
    if (page.png) {
      setMessage('');
      onClose(page.png);
    }
  });
  return (
    <Modal visible={open} animationType="slide" onRequestClose={() => onClose(null)}>
      <SafeAreaView style={styles.screen}>
        <Text style={styles.title}>{title}</Text>
        <Text style={styles.sub}>{sub}</Text>
        <View style={styles.frame}>
          {open ? (
            <WebView
              ref={ref}
              source={{ html: PAGE }}
              originWhitelist={['*']}
              onMessage={onMessage}
              scrollEnabled={false}
              javaScriptEnabled
            />
          ) : null}
        </View>
        <Notice text={message} />
        <View style={styles.buttons}>
          <Button
            title="Limpar"
            type={ButtonType.Outline}
            onPress={() => post(PadAction.Clear)}
            style={styles.clearButton}
          />
          <Button title={button} onPress={() => post(PadAction.Done)} style={styles.doneButton} />
        </View>
        <Button title="Voltar" type={ButtonType.Outline} onPress={() => onClose(null)} />
      </SafeAreaView>
    </Modal>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.background, padding: 16, gap: 10 },
  title: { fontSize: 16.5, fontWeight: '800', color: colors.title },
  sub: { fontSize: 11.5, color: colors.muted },
  // .ds-area: the pad stays white, like paper
  frame: {
    flex: 1,
    borderRadius: 16,
    borderWidth: 2,
    borderStyle: 'dashed',
    borderColor: colors.border,
    overflow: 'hidden',
    backgroundColor: '#fbfcfe',
    minHeight: 220,
  },
  buttons: { flexDirection: 'row', gap: 10 },
  clearButton: { flex: 1 },
  doneButton: { flex: 2 },
});
