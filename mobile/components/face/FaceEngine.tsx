/*
 * Camera + face engine. Shows the camera (inside the WebView) and hands every reading to the app.
 * Who the person is is decided by services/recognition.ts; here the face is only read.
 * Through the ref: capture() (photo + descriptor, to sign a document), enroll(poses) (HR) and switchCamera().
 */
import { forwardRef, useCallback, useEffect, useImperativeHandle, useRef, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { FACE_ENGINE_PAGE } from './faceEnginePage';
import { loadResources } from '@/services/faceResources';
import { WebView, useWebViewBridge } from '@/hooks/useWebViewBridge';
import { errorMessage } from '@/utils/errors';
import type {
  CameraSide,
  Capture,
  Enrollment,
  FaceEngineRef,
  FaceReading,
} from '@/types/faceEngine';

export type {
  CameraSide,
  Capture,
  Enrollment,
  FaceEngineRef,
  FaceReading,
} from '@/types/faceEngine';

interface Props {
  active: boolean;
  /**
   * camera on (default true). false: the page loads the engine (face-api.js + models) with the camera off and opens
   * it when this turns true; it is how the engine kept loaded since the app opened (FaceEngineHost) is ready at once
   */
  camera?: boolean;
  side?: CameraSide;
  onReading?: (reading: FaceReading) => void;
  onNoFace?: () => void;
  onReady?: () => void;
}

/** messages posted by the page (faceEnginePage.ts) */
type PageMessage =
  | { type: 'page-ready' | 'ready' | 'no-face' | 'camera-ready' }
  | ({ type: 'reading' } & FaceReading)
  | { type: 'progress'; id: number; text: string; vectors: number }
  | { type: 'reply'; id: number; ok: boolean; data?: unknown; error?: string }
  | { type: 'error' | 'camera-error'; message: string };

interface PendingRequest {
  resolve: (value: unknown) => void;
  reject: (error: Error) => void;
  progress?: (text: string, vectors: number) => void;
}

const EngineState = { Loading: 'loading', Ready: 'ready', Error: 'error' } as const;
type EngineState = (typeof EngineState)[keyof typeof EngineState];

export const FaceEngine = forwardRef<FaceEngineRef, Props>(function FaceEngine(
  { active, camera = true, side = 'user', onReading, onNoFace, onReady },
  ref,
) {
  const [state, setState] = useState<EngineState>(EngineState.Loading);
  const [cameraReady, setCameraReady] = useState(false);
  const [pageReady, setPageReady] = useState(false);
  const [error, setError] = useState('');
  const [cameraError, setCameraError] = useState('');
  const latest = useRef({ onReading, onNoFace, onReady, side, camera });
  const requests = useRef(new Map<number, PendingRequest>());
  const nextId = useRef(1);

  useEffect(() => {
    latest.current = { onReading, onNoFace, onReady, side, camera };
  }, [onReading, onNoFace, onReady, side, camera]);

  const handleMessage = async (message: PageMessage) => {
    switch (message.type) {
      case 'page-ready':
        setPageReady(true);
        cameraSent.current = latest.current.camera;
        // the camera first (small message): it shows while face-api.js and the weights (megabytes) are sent
        if (latest.current.camera) post({ type: 'open', side: latest.current.side });
        try {
          const resources = await loadResources();
          inject(resources.faceApi);
          post({
            type: 'start',
            models: resources.models,
            side: latest.current.side,
            camera: latest.current.camera,
          });
        } catch (loadError) {
          setState(EngineState.Error);
          setError(errorMessage(loadError));
        }
        break;
      case 'camera-ready':
        setCameraReady(true);
        setCameraError('');
        break;
      case 'camera-error':
        setCameraError(message.message);
        break;
      case 'ready':
        if (latest.current.camera) setCameraReady(true);
        setState(EngineState.Ready);
        latest.current.onReady?.();
        break;
      case 'reading':
        latest.current.onReading?.(message);
        break;
      case 'no-face':
        latest.current.onNoFace?.();
        break;
      case 'progress':
        requests.current.get(message.id)?.progress?.(message.text, message.vectors);
        break;
      case 'reply': {
        const pending = requests.current.get(message.id);
        requests.current.delete(message.id);
        if (pending) {
          if (message.ok) pending.resolve(message.data);
          else pending.reject(new Error(message.error || 'Falha no motor de rosto'));
        }
        break;
      }
      case 'error':
        setState((current) => (current === EngineState.Ready ? current : EngineState.Error));
        setError((current) => current || message.message);
        break;
    }
  };

  const {
    ref: web,
    post,
    inject,
    onMessage,
  } = useWebViewBridge<PageMessage>('__faceEngine', (message) => {
    handleMessage(message);
  });

  const request = useCallback(
    <T,>(message: Record<string, unknown>, progress?: PendingRequest['progress']): Promise<T> =>
      new Promise<T>((resolve, reject) => {
        const id = nextId.current++;
        requests.current.set(id, {
          resolve: resolve as (value: unknown) => void,
          reject,
          progress,
        });
        post({ ...message, id });
      }),
    [post],
  );

  useImperativeHandle(
    ref,
    () => ({
      capture: (options) => request<Capture>({ type: 'capture', free: !!options?.free }),
      enroll: (poses, onProgress) => request<Enrollment>({ type: 'enroll', poses }, onProgress),
      switchCamera: async (cameraSide) => {
        await request({ type: 'camera', side: cameraSide });
      },
    }),
    [request],
  );

  useEffect(() => {
    if (state === EngineState.Ready) post({ type: 'active', value: active });
  }, [active, state, post]);

  // camera turned on/off after the page loaded (the engine stays loaded): only the camera opens or closes
  const cameraSent = useRef(camera);
  useEffect(() => {
    if (!pageReady || cameraSent.current === camera) return;
    cameraSent.current = camera;
    if (camera) post({ type: 'open', side: latest.current.side });
    else {
      post({ type: 'close' });
      setCameraReady(false);
      setCameraError('');
    }
  }, [camera, pageReady, post]);

  return (
    <View style={StyleSheet.absoluteFill}>
      <WebView
        ref={web}
        source={{ html: FACE_ENGINE_PAGE, baseUrl: 'https://engine.projecterp.local/' }}
        originWhitelist={['*']}
        onMessage={onMessage}
        javaScriptEnabled
        allowsInlineMediaPlayback
        mediaPlaybackRequiresUserAction={false}
        mediaCapturePermissionGrantType="grant"
        setSupportMultipleWindows={false}
        style={styles.web}
      />
      {/* no "preparing" screen: the camera shows as soon as it starts; it is covered only on error (or just before) */}
      {state === EngineState.Error || cameraError ? (
        <View style={styles.cover}>
          <Text style={styles.text}>{'Câmera: ' + (error || cameraError)}</Text>
        </View>
      ) : !cameraReady ? (
        <View style={[styles.cover, styles.coverBlack]}>
          <ActivityIndicator color="#fff" />
        </View>
      ) : null}
    </View>
  );
});

const styles = StyleSheet.create({
  web: { flex: 1, backgroundColor: '#000' },
  cover: {
    ...StyleSheet.absoluteFill,
    backgroundColor: '#0B1220',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 12,
    padding: 24,
  },
  coverBlack: { backgroundColor: '#000' },
  text: { color: '#E5E7EB', fontSize: 15, textAlign: 'center' },
});
