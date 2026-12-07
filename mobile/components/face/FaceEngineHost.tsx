/*
 * Face engine kept loaded for the whole app: the WebView, face-api.js and the models load ONCE, while the app opens
 * (loading screen), with the camera off. The punch screen does not create its own engine any more: it shows a
 * SharedFaceCamera in its camera area, and the host draws the engine there and only opens the camera, so the screen
 * is ready to recognize as soon as it opens (before, every opening reloaded 1.3 MB of code and ~9 MB of weights).
 *
 * The engine is drawn ABOVE the screens (after the Stack in the root layout), at the place the SharedFaceCamera takes
 * on screen, with the screen decorations (face box, frame, hint) drawn over it by the host. When the screen covers the
 * camera with its own overlays (HR message, countdown, "Ponto registrado") it passes hidden: the engine turns
 * transparent in place and keeps reading (NR-1 samples the face during the countdown). With no camera on (no screen showing it, or
 * the app in the background) the engine is parked off-screen with the camera closed.
 */
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
  type ComponentRef,
  type ReactNode,
} from 'react';
import { StyleSheet, View } from 'react-native';
import { FaceEngine, type FaceReading } from '@/components/face/FaceEngine';

interface Rect {
  x: number;
  y: number;
  w: number;
  h: number;
}

/** what the screen showing the camera asks the host */
interface Slot {
  /** the camera area on the window */
  rect: Rect;
  radius: number;
  /** camera on and reading (screen focused, app in the foreground) */
  active: boolean;
  /** the screen covers the camera area with its own overlay: the engine turns transparent but keeps reading */
  hidden: boolean;
  /** drawn over the camera (face box, frame, hint) */
  overlay: ReactNode;
}

interface Handlers {
  onReading?: (reading: FaceReading) => void;
  onNoFace?: () => void;
}

interface HostContext {
  slot: Slot | null;
  setSlot: (slot: Slot | null) => void;
  handlers: React.RefObject<Handlers>;
  setHandlers: (handlers: Handlers) => void;
}

const Ctx = createContext<HostContext | null>(null);

export function FaceEngineHostProvider({ children }: { children: ReactNode }) {
  const [slot, setSlot] = useState<Slot | null>(null);
  const handlers = useRef<Handlers>({});
  const setHandlers = useCallback((h: Handlers) => {
    handlers.current = h;
  }, []);
  return <Ctx.Provider value={{ slot, setSlot, handlers, setHandlers }}>{children}</Ctx.Provider>;
}

/** the engine itself; goes in the root layout right after the Stack (so it is drawn above the screens) */
export function FaceEngineLayer() {
  const host = useContext(Ctx);
  const layer = useRef<ComponentRef<typeof View>>(null);
  const [origin, setOrigin] = useState({ x: 0, y: 0 });
  const measure = useCallback(
    () => layer.current?.measureInWindow((x, y) => setOrigin({ x, y })),
    [],
  );
  if (!host) return null;
  const { slot, handlers } = host;
  const on = !!slot && slot.active;
  const shown = on && !slot.hidden;
  // hidden (countdown, HR message): the engine stays in place and size, only transparent. Parking it off-screen made
  // iOS (WKWebView) pause the video, and after a cancel the camera came back frozen and stopped recognizing
  const place = on
    ? {
        left: slot.rect.x - origin.x,
        top: slot.rect.y - origin.y,
        width: slot.rect.w,
        height: slot.rect.h,
        borderRadius: slot.radius,
        opacity: shown ? 1 : 0,
      }
    : styles.parked;
  return (
    <View ref={layer} pointerEvents="none" style={StyleSheet.absoluteFill} onLayout={measure}>
      <View style={[styles.place, place]}>
        <FaceEngine
          active={on}
          camera={on}
          onReading={(reading) => handlers.current.onReading?.(reading)}
          onNoFace={() => handlers.current.onNoFace?.()}
        />
        {shown ? slot.overlay : null}
      </View>
    </View>
  );
}

/** how long after the screen appears its position is measured again (the opening animation moves it) */
const REMEASURE_MS = [80, 200, 400, 700];

/**
 * The camera area of a screen, drawn by the host with the engine already loaded. Takes the space of its parent (put it
 * where the FaceEngine was); children are drawn over the camera.
 */
export function SharedFaceCamera({
  active,
  hidden = false,
  radius = 0,
  onReading,
  onNoFace,
  children,
}: {
  active: boolean;
  hidden?: boolean;
  radius?: number;
  onReading?: (reading: FaceReading) => void;
  onNoFace?: () => void;
  children?: ReactNode;
}) {
  const host = useContext(Ctx);
  const area = useRef<ComponentRef<typeof View>>(null);
  const [rect, setRect] = useState<Rect | null>(null);

  // the latest handlers, without re-registering the slot on every reading
  const setHandlers = host?.setHandlers;
  useEffect(() => {
    setHandlers?.({ onReading, onNoFace });
  });

  const measure = useCallback(() => {
    area.current?.measureInWindow((x, y, w, h) => {
      if (!w || !h) return;
      setRect((r) => (r && r.x === x && r.y === y && r.w === w && r.h === h ? r : { x, y, w, h }));
    });
  }, []);

  useEffect(() => {
    const timers = REMEASURE_MS.map((ms) => setTimeout(measure, ms));
    return () => timers.forEach(clearTimeout);
  }, [measure]);

  const setSlot = host?.setSlot;
  useEffect(() => {
    if (!setSlot || !rect) return;
    setSlot({ rect, radius, active, hidden, overlay: children });
  }, [setSlot, rect, radius, active, hidden, children]);

  // leaving the screen: the camera closes and the engine is parked (still loaded)
  useEffect(() => () => setSlot?.(null), [setSlot]);

  return <View ref={area} style={StyleSheet.absoluteFill} onLayout={measure} collapsable={false} />;
}

const styles = StyleSheet.create({
  place: { position: 'absolute', overflow: 'hidden', backgroundColor: '#000' },
  // off-screen, tiny: the WebView stays loaded (and reading, when hidden during the countdown) without being seen
  parked: { left: -8, top: -8, width: 4, height: 4 },
});
