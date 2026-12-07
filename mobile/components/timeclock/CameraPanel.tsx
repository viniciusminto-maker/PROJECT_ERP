import { StyleSheet, Text, View, type LayoutChangeEvent } from 'react-native';
import { type PermissionResponse } from 'expo-camera';
import { type FaceReading } from '@/components/face/FaceEngine';
import { SharedFaceCamera } from '@/components/face/FaceEngineHost';
import { Button } from '@/components/base';
import { Radial } from '@/components/Gradient';
import type { ScreenBox } from '@/utils/timeClock';

/** radius of the camera area (.cam-wrap) */
const RADIUS = 28;

/*
 * .cam-wrap: the camera with the face box, the frame and the hint below. The camera is the engine kept loaded since
 * the app opened (SharedFaceCamera / FaceEngineHost): opening this screen only turns the camera on. covered: the
 * screen draws its own overlay over the camera (HR message, countdown, "Ponto registrado").
 */
export function CameraPanel({
  locked,
  onLayout,
  permission,
  requestPermission,
  engineActive,
  covered,
  onReading,
  onNoFace,
  box,
  someoneIn,
  hint,
}: {
  locked: boolean;
  onLayout: (e: LayoutChangeEvent) => void;
  permission: PermissionResponse | null;
  requestPermission: () => void;
  engineActive: boolean;
  covered: boolean;
  onReading: (l: FaceReading) => void;
  onNoFace: () => void;
  box: ScreenBox | null;
  someoneIn: boolean;
  hint: string;
}) {
  // drawn over the camera (by the host, above the engine)
  const decorations = (
    <>
      {box ? (
        <View
          pointerEvents="none"
          style={[styles.box, box, { borderColor: someoneIn ? '#10B981' : '#60A5FA' }]}
        />
      ) : null}
      {/* inner border (box-shadow inset) and frame corners (.cam-guia b) */}
      <View
        pointerEvents="none"
        style={[StyleSheet.absoluteFill, styles.camBorder, locked && styles.camBorderOn]}
      />
      <View pointerEvents="none" style={StyleSheet.absoluteFill}>
        <View style={[styles.corner, styles.c1, locked && styles.cornerOn]} />
        <View style={[styles.corner, styles.c2, locked && styles.cornerOn]} />
        <View style={[styles.corner, styles.c3, locked && styles.cornerOn]} />
        <View style={[styles.corner, styles.c4, locked && styles.cornerOn]} />
      </View>
      <View style={[styles.hint, locked && styles.hintOn]} pointerEvents="none">
        <Text style={styles.hintText}>{hint}</Text>
      </View>
    </>
  );
  return (
    <View style={[styles.camera, locked && styles.cameraLocked]} onLayout={onLayout}>
      <Radial
        id="fundoCam"
        cx={0.5}
        cy={0.2}
        rx={1.2}
        ry={0.9}
        stops={[
          ['#1b2740', 0],
          ['#0b1220', 1],
        ]}
      />
      {permission?.granted ? (
        <SharedFaceCamera
          active={engineActive}
          hidden={covered}
          radius={RADIUS}
          onReading={onReading}
          onNoFace={onNoFace}
        >
          {decorations}
        </SharedFaceCamera>
      ) : (
        <>
          <View style={styles.noCamera}>
            <Text style={styles.light}>O ponto precisa da câmera para reconhecer o rosto.</Text>
            <Button title="Permitir a câmera" icon="face" onPress={requestPermission} />
          </View>
          {decorations}
        </>
      )}
    </View>
  );
}

const CORNER = 26;

const styles = StyleSheet.create({
  // .cam-wrap: radius 28, dark radial gradient, light inner border; locked = 3px teal border
  camera: {
    flex: 1,
    minHeight: 0,
    borderRadius: RADIUS,
    overflow: 'hidden',
    backgroundColor: '#0b1220',
    shadowColor: '#000',
    shadowOpacity: 0.5,
    shadowRadius: 20,
    shadowOffset: { width: 0, height: 18 },
    elevation: 10,
  },
  cameraLocked: { shadowColor: '#1fc3a4', shadowOpacity: 0.38 },
  camBorder: { borderRadius: RADIUS, borderWidth: 1, borderColor: 'rgba(255,255,255,0.08)' },
  camBorderOn: { borderWidth: 3, borderColor: '#1fc3a4' },
  noCamera: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24, gap: 16 },
  light: { color: '#e5eaf2', fontSize: 15, textAlign: 'center', lineHeight: 22 },
  box: { position: 'absolute', borderWidth: 3, borderRadius: 14 },
  corner: {
    position: 'absolute',
    width: CORNER,
    height: CORNER,
    borderColor: 'rgba(255,255,255,0.85)',
  },
  cornerOn: { borderColor: '#1fc3a4' },
  c1: { left: 14, top: 14, borderLeftWidth: 3, borderTopWidth: 3, borderTopLeftRadius: 12 },
  c2: { right: 14, top: 14, borderRightWidth: 3, borderTopWidth: 3, borderTopRightRadius: 12 },
  c3: {
    left: 14,
    bottom: 14,
    borderLeftWidth: 3,
    borderBottomWidth: 3,
    borderBottomLeftRadius: 12,
  },
  c4: {
    right: 14,
    bottom: 14,
    borderRightWidth: 3,
    borderBottomWidth: 3,
    borderBottomRightRadius: 12,
  },
  // .cam-hint
  hint: {
    position: 'absolute',
    bottom: 14,
    alignSelf: 'center',
    maxWidth: '92%',
    backgroundColor: 'rgba(15,23,42,0.78)',
    borderRadius: 99,
    paddingVertical: 11,
    paddingHorizontal: 18,
    shadowColor: '#000',
    shadowOpacity: 0.25,
    shadowRadius: 9,
    shadowOffset: { width: 0, height: 6 },
    elevation: 6,
  },
  hintOn: { backgroundColor: 'rgba(18,165,138,0.92)' },
  hintText: { color: '#fff', fontSize: 14.5, textAlign: 'center', fontWeight: '700' },
});
