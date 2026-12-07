/*
 * MY PPE (#scr-epi of app 2.x, by the face): what is with me (with the next replacement), the warehouse button for the
 * materials manager and my deliveries/returns with the term PDF. Without internet it shows the last stored copy.
 * Coming from the PPE menu as a "manager" (destination = a warehouse tab), the manager goes straight to that tab.
 */
import { errorMessage } from '@/utils/errors';
import { PpeOrigin } from '@/constants/routes';
import { useCallback, useEffect, useRef, useState } from 'react';
import { RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import { router, useLocalSearchParams } from 'expo-router';
import type { MyPpe } from '@/api/ppe';
import { RequestError, isNetworkError } from '@/api/request';
import { brDate, brDateTime, isoDateKey, localDay, toBrDate } from '@/utils/dates';
import { cachedMyPpe, cachedPpeTerm, loadMyPpe, loadPpeTerm } from '@/services/myPpe';
import { openWarehouseSession } from '@/services/ppe/warehouseSession';
import { useApp } from '@/context/AppContext';
import { Button, Card, shared } from '@/components/base';
import { Icon } from '@/components/Icon';
import { PdfModal } from '@/components/PdfModal';
import { usePdfLoader } from '@/hooks/usePdfLoader';
import { WideTile } from '@/components/MenuParts';
import { Gate, GateMode, CurrentEmployment } from '@/components/Gate';
import { useSubtitle } from '@/hooks/useSubtitle';
import { ListedMovementType, MovementStatus, WarehouseAccessType } from '@/types/warehouse';
import { toast } from '@/components/Toast';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

const TYPE_LABEL: Record<string, string> = {
  [ListedMovementType.Delivery]: 'Entrega',
  [ListedMovementType.Return]: 'Devolução',
  [ListedMovementType.Transport]: 'Transporte',
  [ListedMovementType.Disposal]: 'Descarte',
};

function Ppe({ destination }: { destination?: string }) {
  const { api, employee } = useApp();
  const pk = employee?.employment.pk ?? '';
  useSubtitle(employee?.person.name);
  const [mine, setMine] = useState<MyPpe | null>(null);
  const [cachedAt, setCachedAt] = useState<number | null>(null);
  const [msg, setMsg] = useState('');
  const [loading, setLoading] = useState(false);
  const term = usePdfLoader();
  const destinationDone = useRef(false);

  const manager = useCallback(
    (tab?: string) => {
      if (!employee) return;
      openWarehouseSession({
        type: WarehouseAccessType.Manager,
        pk,
        name: employee.person.name,
      });
      if (tab) router.replace({ pathname: '/warehouse', params: { tab } });
      else router.push('/warehouse');
    },
    [employee, pk],
  );

  const load = useCallback(async () => {
    if (!api || !pk) return;
    setLoading(true);
    try {
      setMine(await loadMyPpe(api, pk));
      setCachedAt(null);
      setMsg('');
    } catch (error) {
      const cached = await cachedMyPpe(pk);
      if (cached) {
        setMine(cached.value);
        setCachedAt(cached.savedAt ?? null);
      }
      setMsg(
        error instanceof RequestError && error.needsFace
          ? 'Reconheça o rosto de novo com internet para ver os EPIs.'
          : cached
            ? ''
            : isNetworkError(error)
              ? 'Sem internet e nada guardado ainda: conecte uma vez para ver seus EPIs.'
              : errorMessage(error),
      );
    } finally {
      setLoading(false);
    }
  }, [api, pk]);

  useDeferredLoad(load);

  // came from the PPE menu as a manager: goes straight to the tab; whoever is not a manager gets the notice
  useEffect(() => {
    if (!destination || !mine || destinationDone.current) return;
    destinationDone.current = true;
    if (mine.isManager) manager(destination);
    else toast('Você não é gestor de materiais: entre com o login do portal.', 'warn');
  }, [destination, mine, manager]);

  const openTerm = (id: number, code?: string) =>
    term.open(
      async (session) => {
        const file = await loadPpeTerm(session, pk, id);
        return {
          base64: file.pdfBase64,
          name: file.name || `termo-${code || id}.pdf`,
          sub: employee?.person.name,
        };
      },
      {
        cached: async () => {
          const cached = await cachedPpeTerm(id);
          return cached
            ? { base64: cached.pdfBase64, name: cached.name, sub: employee?.person.name }
            : null;
        },
        offlineMessage:
          'Sem internet: abra o termo uma vez com internet para ele ficar guardado no aparelho.',
      },
    );

  if (!employee) return <Text style={shared.empty}>Identifique-se primeiro.</Text>;
  const today = localDay();

  return (
    <ScrollView
      style={shared.screen}
      contentContainerStyle={styles.body}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
    >
      <CurrentEmployment onSwitch={load} />
      {!mine && loading ? <Text style={styles.empty}>Carregando…</Text> : null}
      {!mine && msg ? <Text style={styles.empty}>{msg}</Text> : null}
      {mine ? (
        <>
          <Text style={styles.secH}>COMIGO AGORA</Text>
          {mine.holdings.length ? (
            mine.holdings.map((holding) => {
              const expired =
                !!holding.nextReplacementAt &&
                isoDateKey(holding.nextReplacementAt) < isoDateKey(today);
              return (
                <Card key={holding.materialId} style={styles.withMe}>
                  <View style={styles.photo}>
                    <Icon name="ppePhoto" size={26} color="#5eead4" />
                  </View>
                  <View style={{ flex: 1, minWidth: 0 }}>
                    <Text style={styles.tx}>{holding.description}</Text>
                    <Text style={styles.txs}>
                      {holding.balance} un.{holding.ca ? ' · CA ' + holding.ca : ''}
                      {holding.lastDeliveryAt
                        ? ' · recebi em ' + brDate(holding.lastDeliveryAt)
                        : ''}
                    </Text>
                  </View>
                  {holding.nextReplacementAt ? (
                    <Text style={[styles.replacement, expired && styles.replacementDue]}>
                      {expired ? 'trocar já' : 'troca ' + toBrDate(holding.nextReplacementAt)}
                    </Text>
                  ) : null}
                </Card>
              );
            })
          ) : (
            <Text style={styles.empty}>Nenhum EPI com você.</Text>
          )}
          {mine.isManager ? (
            <WideTile
              title="Almoxarifado (gestor de materiais)"
              sub="fazer requisições e entregar EPI"
              icon="key"
              ppe
              style={{ marginTop: 16 }}
              onPress={() => manager()}
            />
          ) : (
            <Text style={[styles.hint, { marginTop: 12 }]}>
              Para pedir material, fale com o almoxarifado ou com o gestor de materiais.
            </Text>
          )}
          {mine.movements.length ? (
            <>
              <Text style={[styles.secH, { marginTop: 16 }]}>MINHAS ENTREGAS E DEVOLUÇÕES</Text>
              {mine.movements.map((movement) => (
                <Card key={movement.id} style={styles.withMe}>
                  <View style={{ flex: 1, minWidth: 0 }}>
                    <Text style={styles.tx}>
                      {(TYPE_LABEL[movement.type || ListedMovementType.Delivery] ?? movement.type) +
                        ' · ' +
                        (movement.code ?? '')}
                    </Text>
                    {movement.items ? <Text style={styles.txs}>{movement.items}</Text> : null}
                    <Text style={styles.txs}>
                      {brDateTime(movement.completedAt || movement.createdAt || '')}
                    </Text>
                  </View>
                  {movement.status === MovementStatus.Completed ? (
                    <Button
                      title="Termo"
                      icon="cloud"
                      onPress={() => openTerm(movement.id, movement.code)}
                      height={36}
                      style={styles.term}
                    />
                  ) : (
                    <Text style={styles.st}>
                      {movement.status === MovementStatus.InTransit
                        ? 'em trânsito'
                        : 'aguardando retirada'}
                    </Text>
                  )}
                </Card>
              ))}
            </>
          ) : null}
          {cachedAt ? (
            <Text style={[styles.hint, { marginTop: 10 }]}>
              Sem internet: mostrando o que estava guardado em {brDateTime(cachedAt)}.
            </Text>
          ) : null}
          {msg ? (
            <Text style={[styles.hint, { marginTop: 10, color: '#fca5a5' }]}>{msg}</Text>
          ) : null}
        </>
      ) : null}
      <PdfModal title="Termo de EPI" load={term.loader} onClose={term.close} />
    </ScrollView>
  );
}

export default function PpeScreen() {
  const { destination, origin } = useLocalSearchParams<{ destination?: string; origin?: string }>();
  // idle in My PPE (coming from the PPE menu) goes back to the PPE menu, not to the start
  const expire =
    origin === PpeOrigin.PpeMenu
      ? () => (router.canGoBack() ? router.back() : router.replace('/ppeMenu'))
      : undefined;
  return (
    <Gate mode={GateMode.Ppe} onExpire={expire}>
      <Ppe destination={destination} />
    </Gate>
  );
}

const styles = StyleSheet.create({
  body: { paddingHorizontal: 16, paddingTop: 14, paddingBottom: 24 },
  secH: {
    fontSize: 11.5,
    fontWeight: '800',
    color: '#9aa7bd',
    letterSpacing: 0.92,
    marginBottom: 10,
  },
  empty: {
    paddingVertical: 32,
    paddingHorizontal: 16,
    textAlign: 'center',
    color: '#9aa7bd',
    fontSize: 13,
    lineHeight: 19.5,
    backgroundColor: '#172033',
    borderWidth: 1.5,
    borderStyle: 'dashed',
    borderColor: '#2a3650',
    borderRadius: 18,
    overflow: 'hidden',
  },
  // .ep-comigo / .ep-req
  withMe: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    paddingVertical: 10,
    paddingHorizontal: 12,
    marginBottom: 8,
  },
  photo: {
    width: 52,
    height: 52,
    borderRadius: 12,
    backgroundColor: 'rgba(255,255,255,0.06)',
    borderWidth: 1,
    borderColor: '#2a3650',
    alignItems: 'center',
    justifyContent: 'center',
  },
  tx: { fontSize: 14, fontWeight: '700', color: '#eef2f8' },
  txs: { fontSize: 11.5, color: '#9aa7bd', marginTop: 2 },
  replacement: {
    fontSize: 11,
    fontWeight: '800',
    paddingVertical: 4,
    paddingHorizontal: 8,
    borderRadius: 999,
    backgroundColor: 'rgba(31,195,164,0.14)',
    color: '#5eead4',
    overflow: 'hidden',
  },
  replacementDue: { backgroundColor: 'rgba(239,68,68,0.16)', color: '#fca5a5' },
  hint: { color: '#9aa7bd', fontSize: 12 },
  st: {
    fontSize: 11,
    fontWeight: '800',
    paddingVertical: 4,
    paddingHorizontal: 8,
    borderRadius: 999,
    backgroundColor: 'rgba(245,158,11,0.16)',
    color: '#fcd34d',
    overflow: 'hidden',
  },
  term: { paddingHorizontal: 12, minHeight: 36 },
});
