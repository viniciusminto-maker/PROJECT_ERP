/*
 * MENU (start screen of app 2.x, #scr-menu): navy radial gradient background, header with the logo, the base and
 * device names and the ⋮ ("Este aparelho"); network, clock and GPS; who is signed in; the 4 square buttons;
 * "Materiais e EPIs" and "Mais opções"; the mode label at the bottom. Swiping left opens the PPE menu.
 */
import { Mode } from '@/types/device';
import { DOUBLE_BACK_MS, GPS_CHECK_INTERVAL_MS, MENU_CLOCK_MS } from '@/constants/timeClock';
import { useCallback, useEffect, useRef, useState } from 'react';
import {
  BackHandler,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
  useWindowDimensions,
} from 'react-native';
import * as Location from 'expo-location';
import { router, useFocusEffect } from 'expo-router';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useApp } from '@/context/AppContext';
import { moreOptions, deviceMenu } from '@/context/appActions';
import { Icon } from '@/components/Icon';
import { Tile, MenuBackground, WideTile, useSwipe, SwipeSide } from '@/components/MenuParts';
import { KebabButton, MenuLogo, MenuHeader } from '@/components/Header';
import { toast } from '@/components/Toast';
import { brDate, timeWithSeconds } from '@/utils/dates';

export default function MenuScreen() {
  const app = useApp();
  const { employee, device, online, company, deviceName, pendingDocs } = app;
  const kiosk = device?.mode === Mode.Kiosk;
  const { bottom } = useSafeAreaInsets();
  const { height } = useWindowDimensions();
  const low = height <= 680;
  const [now, setNow] = useState(() => new Date());
  const [gps, setGps] = useState(true);
  const backAt = useRef(0);

  useEffect(() => {
    const clock = setInterval(() => setNow(new Date()), MENU_CLOCK_MS);
    return () => clearInterval(clock);
  }, []);

  // GPS: permission not denied = "DISP." (like 2.x)
  const checkGps = useCallback(() => {
    Location.getForegroundPermissionsAsync()
      .then((p) => setGps(p.status !== Location.PermissionStatus.DENIED))
      .catch(() => setGps(false));
  }, []);
  useEffect(() => {
    const gpsCheck = setInterval(checkGps, GPS_CHECK_INTERVAL_MS);
    return () => clearInterval(gpsCheck);
  }, [checkGps]);

  const { signOut, countDocs } = app;
  const key = employee?.person.key;
  useFocusEffect(
    useCallback(() => {
      checkGps();
      // back on the menu: kiosk mode releases the person (the next one does not inherit the session)
      if (kiosk && key) signOut();
      else if (key) countDocs().catch(() => {});
      // BACK on the menu: press again within 2 s to leave the app (never closes by accident)
      const sub = BackHandler.addEventListener('hardwareBackPress', () => {
        if (Date.now() - backAt.current < DOUBLE_BACK_MS) {
          BackHandler.exitApp();
          return true;
        }
        backAt.current = Date.now();
        toast('Toque voltar de novo para sair', 'warn');
        return true;
      });
      return () => sub.remove();
    }, [kiosk, key, signOut, countDocs, checkGps]),
  );

  const swipe = useSwipe((side) => side === SwipeSide.Left && router.push('/ppeMenu'));

  return (
    <View style={styles.screen} {...swipe}>
      <MenuBackground />
      <MenuHeader
        title={company || 'Ponto'}
        sub={deviceName}
        left={<MenuLogo />}
        right={<KebabButton icon="menu" label="Este aparelho" onPress={() => deviceMenu(app)} />}
      />
      <ScrollView contentContainerStyle={[styles.body, { paddingBottom: 18 + bottom }]}>
        <View style={styles.status}>
          <View style={styles.st}>
            <Icon name="wifi" size={34} color={online ? '#1fc3a4' : '#8a97ad'} />
            <Text style={[styles.stText, online && styles.ok]}>
              {online ? 'ONLINE' : 'OFFLINE'}
            </Text>
          </View>
          <View style={{ flex: 1, alignItems: 'center' }}>
            <Text style={[styles.time, low && { fontSize: 36, lineHeight: 38 }]}>
              {timeWithSeconds(now)}
            </Text>
            <Text style={styles.date}>{brDate(now)}</Text>
          </View>
          <View style={styles.st}>
            <Icon name="gps" size={34} color={gps ? '#1fc3a4' : '#8a97ad'} />
            <Text style={[styles.stText, gps && styles.ok]}>{gps ? 'DISP.' : 'SEM GPS'}</Text>
          </View>
        </View>

        <View style={styles.who}>
          {employee ? (
            <>
              <Text style={styles.whoName} numberOfLines={1}>
                {employee.person.name}
              </Text>
              {!kiosk ? (
                <Text style={styles.whoSub} numberOfLines={1}>
                  {String(employee.employment.company ?? '')}
                </Text>
              ) : null}
            </>
          ) : kiosk ? (
            <Text style={styles.whoSub}>Modo quiosque</Text>
          ) : null}
        </View>

        <View style={styles.grid}>
          <Tile
            title="Marcação de Ponto"
            sub="Reconhecimento facial"
            icon="face"
            onPress={() => router.push('/clockIn')}
            low={low}
          />
          <Tile
            title="Espelho"
            sub="Horas do período"
            icon="cal"
            onPress={() => router.push('/timesheet')}
            low={low}
          />
          <Tile
            title="Comprovantes"
            sub="Pontos batidos"
            icon="receipt"
            onPress={() => router.push('/receipts')}
            low={low}
          />
          <Tile
            title="Documentos"
            sub="Assinar"
            icon="doc"
            onPress={() => router.push('/documents')}
            badge={employee ? pendingDocs : 0}
            low={low}
          />
        </View>
        <WideTile
          title="Materiais e EPIs"
          sub="meus EPIs e almoxarifado · ou arraste para o lado"
          icon="ppe"
          ppe
          onPress={() => router.push('/ppeMenu')}
        />
        <WideTile
          title="Mais opções"
          sub="editar fotos com senha"
          icon="key"
          onPress={() => moreOptions(app)}
        />

        {!low ? (
          <View style={styles.footer}>
            <Pressable
              onPress={() => deviceMenu(app)}
              accessibilityRole="button"
              accessibilityLabel="Este aparelho"
            >
              <Text style={[styles.mode, kiosk && styles.modeKiosk]}>
                {kiosk ? 'MODO QUIOSQUE' : 'MODO PESSOAL'}
              </Text>
            </Pressable>
          </View>
        ) : null}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: '#141c2e' },
  body: {
    flexGrow: 1,
    paddingTop: 18,
    paddingHorizontal: 16,
    width: '100%',
    maxWidth: 640,
    alignSelf: 'center',
  },
  status: { flexDirection: 'row', alignItems: 'center', marginTop: 4, marginBottom: 10 },
  st: { width: 72, alignItems: 'center', gap: 4 },
  stText: { fontSize: 11, letterSpacing: 0.88, fontWeight: '800', color: '#8a97ad' },
  ok: { color: '#1fc3a4' },
  time: {
    fontSize: 44,
    fontWeight: '800',
    letterSpacing: -1,
    color: '#fff',
    lineHeight: 46,
    fontVariant: ['tabular-nums'],
  },
  date: { fontSize: 19, color: '#c9d2e0', marginTop: 4, fontVariant: ['tabular-nums'] },
  who: { alignItems: 'center', minHeight: 22, marginTop: 4, marginBottom: 18 },
  whoName: { fontWeight: '700', fontSize: 14, color: '#fff' },
  whoSub: { color: '#8a97ad', fontSize: 12 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', rowGap: 12 },
  footer: { marginTop: 'auto', paddingTop: 26, alignItems: 'center' },
  mode: {
    paddingVertical: 7,
    paddingHorizontal: 16,
    borderRadius: 99,
    fontSize: 12,
    fontWeight: '800',
    letterSpacing: 1.44,
    borderWidth: 1,
    borderColor: 'rgba(31,195,164,0.45)',
    color: '#1fc3a4',
    backgroundColor: 'rgba(31,195,164,0.1)',
    overflow: 'hidden',
  },
  modeKiosk: {
    borderColor: 'rgba(251,146,60,0.5)',
    color: '#fb923c',
    backgroundColor: 'rgba(251,146,60,0.1)',
  },
});
