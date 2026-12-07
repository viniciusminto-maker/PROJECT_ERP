import { useEffect } from 'react';
import { View } from 'react-native';
import { Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { AppProvider } from '@/context/AppContext';
import { markTouch } from '@/hooks/useInactivity';
import { colors } from '@/components/base';
import { SheetHost } from '@/components/Sheet';
import { prepareSound } from '@/services/sound';
import { ToastHost } from '@/components/Toast';
import { Header, type HeaderProps } from '@/components/Header';
import { Bridge } from '@/components/webview/Bridge';
import { FaceEngineHostProvider, FaceEngineLayer } from '@/components/face/FaceEngineHost';

// the native splash (#1A2540 background + logo) stays until the app loading screen shows (app/index.tsx)
SplashScreen.preventAutoHideAsync().catch(() => {});

/** header subtitles (the same as app 2.x); a screen can change it with navigation.setOptions({ sub }) */
const SUBTITLE: Record<string, string> = {
  requests: 'Incluir marcação, abonar ou mandar atestado',
  receipts: 'Últimos registros',
  documents: 'Para você assinar',
  warehouse: 'Entre com o login do site',
  hrFaces: 'Entre com o login do site',
};

export default function RootLayout() {
  useEffect(() => {
    prepareSound();
  }, []);
  return (
    <SafeAreaProvider>
      <AppProvider>
        <FaceEngineHostProvider>
          <StatusBar style="light" />
          <View style={{ flex: 1, backgroundColor: colors.background }} onTouchStart={markTouch}>
            <Bridge />
            <Stack
              screenOptions={({ route }) => ({
                header: (props: HeaderProps) => (
                  <Header
                    {...props}
                    sub={(props.options as { sub?: string }).sub ?? SUBTITLE[route.name]}
                  />
                ),
                contentStyle: { backgroundColor: colors.background },
                animation: 'fade_from_bottom',
              })}
            >
              <Stack.Screen name="index" options={{ headerShown: false, animation: 'none' }} />
              <Stack.Screen name="pair" options={{ headerShown: false }} />
              <Stack.Screen
                name="menu"
                options={{ headerShown: false, contentStyle: { backgroundColor: colors.menu } }}
              />
              <Stack.Screen
                name="ppeMenu"
                options={{
                  headerShown: false,
                  animation: 'slide_from_right',
                  contentStyle: { backgroundColor: colors.menu },
                }}
              />
              <Stack.Screen name="clockIn" options={{ headerShown: false }} />
              <Stack.Screen name="timesheet" options={{ title: 'Meu Espelho' }} />
              <Stack.Screen name="requests" options={{ title: 'Pedidos ao RH' }} />
              <Stack.Screen name="receipts" options={{ title: 'Comprovantes' }} />
              <Stack.Screen name="documents" options={{ title: 'Documentos' }} />
              <Stack.Screen name="ppe" options={{ title: 'Meus EPIs' }} />
              <Stack.Screen
                name="warehouse"
                options={{ title: 'Almoxarifado · Materiais e EPIs' }}
              />
              <Stack.Screen name="hrFaces" options={{ title: 'Cadastro de faces' }} />
            </Stack>
            {/* face engine loaded once, while the app opens: the punch screen only turns the camera on */}
            <FaceEngineLayer />
            <SheetHost />
            <ToastHost />
          </View>
        </FaceEngineHostProvider>
      </AppProvider>
    </SafeAreaProvider>
  );
}
