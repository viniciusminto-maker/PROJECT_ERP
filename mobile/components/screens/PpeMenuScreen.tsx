/*
 * PPE MENU (#scr-epimenu of app 2.x; opened by swiping sideways on the menu): "Meus EPIs" by face and the warehouse
 * buttons, which ask for the portal login or the materials manager face and open straight on the chosen function.
 */
import { PpeOrigin } from '@/constants/routes';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { router } from 'expo-router';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { closeWarehouseSession, useWarehouseSession } from '@/services/ppe/warehouseSession';
import { useApp } from '@/context/AppContext';
import { openSheet, CANCEL_BUTTON } from '@/components/Sheet';
import { Tile, MenuBackground, WideTile, useSwipe, SwipeSide } from '@/components/MenuParts';
import { KebabButton, MenuLogo, MenuHeader } from '@/components/Header';
import { toast } from '@/components/Toast';
import { WarehouseTab } from '@/hooks/useWarehouse';
import { WarehouseAccessType } from '@/types/warehouse';

const EntryOption = { Portal: 'portal', Manager: 'manager' } as const;

export default function PpeMenuScreen() {
  const { device } = useApp();
  const access = useWarehouseSession();
  const { bottom } = useSafeAreaInsets();
  const swipe = useSwipe((side) => side === SwipeSide.Right && router.back());

  async function openTab(tab: WarehouseTab) {
    // already signed in to the warehouse (and not signed out): open it directly
    if (access) return router.push({ pathname: '/warehouse', params: { tab } });
    const choice = await openSheet({
      title: 'Almoxarifado',
      sub: 'Como você quer entrar?',
      options: [
        {
          v: EntryOption.Portal,
          title: 'Login do portal',
          sub: 'usuário e senha do site (funciona sem internet depois do 1º acesso)',
          icon: 'key',
        },
        {
          v: EntryOption.Manager,
          title: 'Sou gestor de materiais',
          sub: 'entrar pelo rosto',
          icon: 'face',
        },
      ],
      buttons: [CANCEL_BUTTON],
    });
    if (choice.v === EntryOption.Portal) router.push({ pathname: '/warehouse', params: { tab } });
    else if (choice.v === EntryOption.Manager)
      router.push({ pathname: '/ppe', params: { destination: tab, origin: PpeOrigin.PpeMenu } });
  }

  const who = access
    ? access.type === WarehouseAccessType.Manager
      ? 'gestor ' + access.name
      : access.login
    : '';

  return (
    <View style={styles.screen} {...swipe}>
      <MenuBackground />
      <MenuHeader
        title="Materiais e EPIs"
        sub="arraste para o lado para voltar"
        left={<KebabButton icon="back" label="Voltar" onPress={() => router.back()} />}
        right={<MenuLogo />}
      />
      <ScrollView contentContainerStyle={[styles.body, { paddingBottom: 18 + bottom }]}>
        <WideTile
          title="Meus EPIs"
          sub="o que está comigo · termos · pelo rosto"
          icon="ppe"
          ppe
          style={{ marginTop: 0 }}
          onPress={() => router.push({ pathname: '/ppe', params: { origin: PpeOrigin.PpeMenu } })}
        />
        <View style={styles.secH}>
          <Text style={styles.secT}>ALMOXARIFADO</Text>
          {access ? (
            <View style={{ flexDirection: 'row', alignItems: 'center' }}>
              <Text style={styles.lock}>🔓 {who} · </Text>
              <Pressable
                onPress={() => {
                  closeWarehouseSession(device?.base ?? '');
                  toast('Saiu do almoxarifado.', 'ok');
                }}
                accessibilityRole="button"
              >
                <Text style={styles.signOut}>Sair</Text>
              </Pressable>
            </View>
          ) : (
            <Text style={styles.lock}>🔒 login do portal ou rosto do gestor</Text>
          )}
        </View>
        <View style={styles.grid}>
          <Tile
            title="Entregar"
            sub="nova entrega"
            icon="check"
            onPress={() => openTab(WarehouseTab.Delivery)}
          />
          <Tile
            title="Pendentes"
            sub="requisições"
            icon="clock"
            onPress={() => openTab(WarehouseTab.Pending)}
          />
          <Tile
            title="Devolução"
            sub="receber de volta"
            icon="swap"
            onPress={() => openTab(WarehouseTab.Return)}
          />
          <Tile
            title="Descarte"
            sub="tirar do estoque"
            icon="logout"
            onPress={() => openTab(WarehouseTab.Disposal)}
          />
          <Tile
            title="Inventário"
            sub="contagem"
            icon="cal"
            onPress={() => openTab(WarehouseTab.Inventory)}
          />
          <Tile
            title="Painel"
            sub="CAs e trocas"
            icon="alert"
            onPress={() => openTab(WarehouseTab.Dashboard)}
          />
          <Tile
            title="Apuração"
            sub="entregas e termos"
            icon="receipt"
            onPress={() => openTab(WarehouseTab.Report)}
          />
          <Tile
            title="Materiais"
            sub="cadastrar itens"
            icon="ppe"
            onPress={() => openTab(WarehouseTab.Materials)}
          />
        </View>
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
  // .sec-h (margin 14px 2px 8px) + .ep-lock
  secH: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginTop: 14,
    marginHorizontal: 2,
    marginBottom: 8,
  },
  secT: { fontSize: 11.5, fontWeight: '800', color: '#9aa7bd', letterSpacing: 0.92 },
  lock: { fontSize: 10.5, color: '#9aa7bd', fontWeight: '600' },
  signOut: {
    borderWidth: 1,
    borderColor: 'rgba(248,113,113,0.5)',
    backgroundColor: 'rgba(248,113,113,0.12)',
    color: '#fca5a5',
    borderRadius: 999,
    paddingVertical: 2,
    paddingHorizontal: 10,
    fontSize: 10.5,
    fontWeight: '700',
    marginLeft: 4,
    overflow: 'hidden',
  },
  grid: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', rowGap: 12 },
});
