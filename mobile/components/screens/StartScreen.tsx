/*
 * LOADING (.load-ov of app 2.x): navy radial gradient, pulsing logo, "PROJECT_ERP", teal bar and the message of each
 * step (device data → faces → sync). Fades out and goes to the MENU (start screen) or, when not paired, to the
 * pairing screen.
 */
import { useEffect, useRef, useState } from 'react';
import { Animated, Easing, StyleSheet, Text, View } from 'react-native';
import { router } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { useApp } from '@/context/AppContext';
import { loadResources } from '@/services/faceResources';
import { Logo } from '@/components/base';
import { GRADIENTS, Gradient, Radial } from '@/components/Gradient';

const wait = (ms: number) => new Promise((r) => setTimeout(r, ms));

export default function StartScreen() {
  const app = useApp();
  const appRef = useRef(app);
  useEffect(() => {
    appRef.current = app;
  });
  const [msg, setMsg] = useState('Abrindo…');
  const progress = useState(() => new Animated.Value(3))[0];
  const pulse = useState(() => new Animated.Value(0))[0];
  const end = useState(() => new Animated.Value(1))[0];
  const started = useRef(false);

  useEffect(() => {
    SplashScreen.hideAsync().catch(() => {});
    const loop = Animated.loop(
      Animated.timing(pulse, {
        toValue: 1,
        duration: 1600,
        easing: Easing.inOut(Easing.ease),
        useNativeDriver: true,
      }),
    );
    loop.start();
    return () => loop.stop();
  }, [pulse]);

  useEffect(() => {
    if (!app.loaded || started.current) return;
    started.current = true;
    const stepIndex = (message: string, value: number) => {
      setMsg(message);
      Animated.timing(progress, {
        toValue: value,
        duration: 350,
        easing: Easing.ease,
        useNativeDriver: false,
      }).start();
    };
    (async () => {
      const app = appRef.current;
      if (!app.device) return router.replace('/pair');
      loadResources().catch(() => {}); // loads the face models now: the camera opens ready
      const goNext = () =>
        Animated.timing(end, { toValue: 0, duration: 120, useNativeDriver: true }).start(() =>
          router.replace('/menu'),
        );
      // faces already on the device: opens AT ONCE and syncs in the background (the automatic sync runs by itself)
      if (app.countPeople() > 0) {
        stepIndex('Pronto', 100);
        app.sync(false).catch(() => false);
        return goNext();
      }
      // first time (no face on the device): downloads the faces before opening, otherwise nobody is recognized
      stepIndex('Baixando as faces dos colaboradores…', 40);
      const limit = Date.now() + 120_000;
      while (appRef.current.syncing && Date.now() < limit) await wait(200);
      const ok =
        appRef.current.countPeople() > 0 || (await appRef.current.sync(true).catch(() => false));
      const peopleCount = appRef.current.countPeople();
      stepIndex(
        ok
          ? `${peopleCount} rosto(s) no aparelho`
          : `${appRef.current.syncError() || 'Sem internet'} — abrindo com ${peopleCount} rosto(s)`,
        100,
      );
      if (!ok) await wait(2000);
      goNext();
    })();
  }, [app.loaded, progress, end]);

  return (
    <Animated.View style={[styles.screen, { opacity: end }]}>
      <Radial
        id="fundoCarga"
        cx={0.5}
        cy={0.35}
        rx={1.2}
        ry={1.2}
        stops={[
          ['#24345a', 0],
          ['#1A2540', 0.6],
          ['#121a2e', 1],
        ]}
      />
      <View style={styles.box}>
        <Animated.View
          style={{
            transform: [
              { scale: pulse.interpolate({ inputRange: [0, 0.5, 1], outputRange: [1, 1.06, 1] }) },
            ],
            opacity: pulse.interpolate({ inputRange: [0, 0.5, 1], outputRange: [1, 0.85, 1] }),
          }}
        >
          <Logo size={96} />
        </Animated.View>
        <Text style={styles.name}>
          PROJECT_ERP <Text style={styles.lite}>LITE</Text>
        </Text>
        <View style={styles.bar}>
          <Animated.View
            style={{
              height: '100%',
              width: progress.interpolate({ inputRange: [0, 100], outputRange: ['0%', '100%'] }),
              borderRadius: 999,
              overflow: 'hidden',
            }}
          >
            <Gradient degrees={90} colors={GRADIENTS.loading} style={StyleSheet.absoluteFill} />
          </Animated.View>
        </View>
        <Text style={styles.msg}>{msg}</Text>
      </View>
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: '#1A2540' },
  box: { alignItems: 'center', gap: 14, width: '80%', maxWidth: 320 },
  name: { color: '#fff', fontSize: 22, letterSpacing: 2.64, fontWeight: '500' },
  lite: { color: '#1fc3a4', fontWeight: '800' },
  bar: {
    width: '100%',
    height: 6,
    borderRadius: 999,
    backgroundColor: 'rgba(255,255,255,0.12)',
    overflow: 'hidden',
  },
  msg: { color: '#cbd5e1', fontSize: 12.5, textAlign: 'center', minHeight: 32 },
});
