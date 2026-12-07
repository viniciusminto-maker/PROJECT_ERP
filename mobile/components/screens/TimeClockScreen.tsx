/*
 * PUNCH (#scr-home of app 2.x, lean version): only the camera. Once the face is recognized (2 readings) the app runs
 * the AUTOMATIC CONFIRMATION: HR message (if any) → employment choice (two employments) → 4 s full-screen countdown
 * with Cancelar / Registrar agora, the last punch and the documents notice → registers (beep + vibration) →
 * "Ponto registrado" → back to the menu. The punch goes to the device queue and is sent when there is network
 * (network time, GPS if allowed). Look-alike faces or below 75%: after trying for a few seconds, confirms by CPF.
 */
import { Mode } from '@/types/device';
import { SubtitleStatus } from '@/constants/timeClock';
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { deviceMenu, syncWithNotice } from '@/context/appActions';
import { useTimeClock } from '@/hooks/useTimeClock';
import { HeaderButton, Header } from '@/components/Header';
import { CameraPanel } from '@/components/timeclock/CameraPanel';
import { Countdown } from '@/components/timeclock/Countdown';
import { MessageModal } from '@/components/timeclock/MessageModal';
import { Registered } from '@/components/timeclock/Registered';
import { StatusPill } from '@/components/timeclock/StatusPill';
import { screenBox } from '@/utils/timeClock';

export default function TimeClockScreen() {
  const {
    app,
    permission,
    requestPermission,
    active,
    hint,
    sub,
    subStatus,
    locked,
    faceBox,
    setFaceBox,
    size,
    message,
    pendingPunch,
    done,
    goToMenu,
    onRead,
    onLayout,
    closeMessage,
    endCountdown,
  } = useTimeClock();
  const { employee, device } = app;
  const kiosk = device?.mode === Mode.Kiosk;
  const { bottom } = useSafeAreaInsets();
  // box on screen: the video sits halfway between "contain" (whole image) and "cover" (full screen), mirrored.
  const box = screenBox(faceBox, size);

  const online = app.online && !app.revoked;

  return (
    <View style={styles.screen}>
      <Header
        options={{}}
        navigation={{ goBack: goToMenu }}
        onBack={goToMenu}
        title={
          <View style={{ flexDirection: 'row', alignItems: 'center' }}>
            <Text style={styles.title} numberOfLines={1}>
              Bater Ponto
            </Text>
            <Pressable
              onPress={() => deviceMenu(app)}
              accessibilityRole="button"
              accessibilityLabel="Trocar o modo"
            >
              <Text style={[styles.mode, kiosk && styles.modeKiosk]}>
                {kiosk ? 'QUIOSQUE' : 'PESSOAL'}
              </Text>
            </Pressable>
          </View>
        }
        sub={
          employee && !locked && subStatus === SubtitleStatus.Recognized
            ? employee.person.name + ' — aproxime o rosto'
            : sub
        }
        right={
          <>
            <HeaderButton
              icon="sync"
              label="Sincronizar"
              onPress={() => syncWithNotice(app)}
              spinning={app.syncing}
            />
            <HeaderButton icon="menu" label="Menu" onPress={() => deviceMenu(app)} />
          </>
        }
      />
      {kiosk ? <View style={styles.kioskStripe} /> : null}

      <View style={[styles.body, { paddingBottom: 24 + bottom }]}>
        <StatusPill online={online} text={app.statusText} />

        <CameraPanel
          locked={locked}
          onLayout={onLayout}
          permission={permission}
          requestPermission={requestPermission}
          engineActive={active && !done}
          covered={!!message || !!pendingPunch || !!done}
          onReading={onRead}
          onNoFace={() => setFaceBox(null)}
          box={box}
          someoneIn={!!employee}
          hint={hint}
        />
      </View>

      <MessageModal message={message} onClose={closeMessage} />
      {pendingPunch ? <Countdown c={pendingPunch} onEnd={endCountdown} /> : null}
      {done ? <Registered f={done} /> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: '#0f1624' },
  title: { color: '#fff', fontSize: 16.5, fontWeight: '800', letterSpacing: -0.2, flexShrink: 1 },
  // .modo (PESSOAL) / body.quiosque .modo
  mode: {
    marginLeft: 6,
    fontSize: 10,
    fontWeight: '800',
    letterSpacing: 0.6,
    color: '#bff3e7',
    backgroundColor: 'rgba(31,195,164,0.18)',
    borderWidth: 1,
    borderColor: 'rgba(31,195,164,0.35)',
    borderRadius: 999,
    paddingHorizontal: 8,
    paddingVertical: 2,
    overflow: 'hidden',
  },
  modeKiosk: {
    color: '#fdba74',
    backgroundColor: 'rgba(251,146,60,0.18)',
    borderColor: 'rgba(251,146,60,0.45)',
  },
  kioskStripe: { height: 3, backgroundColor: '#fb923c' },
  body: {
    flex: 1,
    paddingHorizontal: 16,
    paddingTop: 14,
    width: '100%',
    maxWidth: 760,
    alignSelf: 'center',
  },
});
