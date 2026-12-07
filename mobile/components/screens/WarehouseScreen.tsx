/*
 * Warehouse (materials and PPE), like app 2.x: pending, new delivery, return, disposal and inventory work WITHOUT
 * internet (bundle + queue); dashboard, report and materials need internet.
 * Sign in: materials manager (from "Meus EPIs", by face) or portal login (online; offline only users who already
 * signed in on this device, with the 30-day credential).
 */
import { Pressable, ScrollView, Text, View } from 'react-native';
import { Notice, Button, Card, colors, shared, ButtonType, NoticeType } from '@/components/base';
import { PdfModal } from '@/components/PdfModal';
import { PanelLogin } from '@/components/PanelLogin';
import { PendingList } from '@/components/warehouse/PendingList';
import { Movement } from '@/components/warehouse/Movement';
import { InventoryTab } from '@/components/warehouse/InventoryTab';
import { MovementsReport } from '@/components/warehouse/MovementsReport';
import { Dashboard } from '@/components/warehouse/Dashboard';
import { Materials } from '@/components/warehouse/Materials';
import { styles } from '@/components/warehouse/styles';
import { TABS, WarehouseTab, useWarehouse } from '@/hooks/useWarehouse';
import { MovementType, WarehouseAccessType } from '@/types/warehouse';

/** refusals shown in the warning */
const FAILURES_SHOWN = 3;

export default function WarehouseScreen() {
  const {
    device,
    access,
    context,
    tab,
    setTab,
    status,
    term,
    setTerm,
    openTerm,
    success,
    setSuccess,
    refreshStatus,
    signIn,
    signOut,
    completed,
  } = useWarehouse();

  if (!device) return null;
  if (!context || !access)
    return (
      <ScrollView style={shared.screen} contentContainerStyle={shared.content}>
        <PanelLogin
          title="Almoxarifado (login do portal)"
          hint="Mesmo usuário e senha do painel. Sem internet funciona se este usuário já entrou neste aparelho com internet (vale 30 dias)."
          onSignIn={signIn}
        />
      </ScrollView>
    );

  return (
    <View style={shared.screen}>
      <View style={{ padding: 12, gap: 8 }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <Text style={{ flex: 1, color: colors.text, fontWeight: '700' }} numberOfLines={1}>
            {access.type === WarehouseAccessType.Manager
              ? `Gestor: ${access.name}`
              : `Usuário: ${access.login}`}
            {status.offline || (access.type === WarehouseAccessType.Portal && !access.token)
              ? ' · SEM INTERNET'
              : ''}
          </Text>
          <Button
            title="Sair"
            type={ButtonType.Outline}
            onPress={signOut}
            style={{ minHeight: 38 }}
          />
        </View>
        {status.queue ? (
          <Notice
            type={NoticeType.Info}
            text={`${status.queue} registro(s) guardado(s) no aparelho, aguardando envio.`}
          />
        ) : null}
        {status.failures.length ? (
          <Notice
            text={
              'Recusados pelo servidor: ' + status.failures.slice(0, FAILURES_SHOWN).join(' · ')
            }
          />
        ) : null}
        {success ? (
          <Card style={{ gap: 8, borderColor: colors.green }}>
            <Text style={{ color: colors.greenText, fontWeight: '800' }}>✓ {success.message}</Text>
            {success.id ? (
              <Button
                title="Ver o termo"
                type={ButtonType.Outline}
                onPress={() => success.id && openTerm(success.id)}
              />
            ) : null}
            <Button title="Ok" type={ButtonType.Outline} onPress={() => setSuccess(null)} />
          </Card>
        ) : null}
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={{ gap: 8 }}
        >
          {TABS.map(([key, label]) => (
            <Pressable
              key={key}
              onPress={() => setTab(key)}
              style={[styles.chip, tab === key && styles.chipOn]}
            >
              <Text style={[styles.chipText, tab === key && shared.chipTextOn]}>{label}</Text>
            </Pressable>
          ))}
        </ScrollView>
      </View>
      <ScrollView
        contentContainerStyle={[shared.content, { paddingTop: 0 }]}
        keyboardShouldPersistTaps="handled"
      >
        {tab === WarehouseTab.Pending ? (
          <PendingList context={context} onCompleted={completed} />
        ) : null}
        {tab === WarehouseTab.Delivery ? (
          <Movement context={context} type={MovementType.Delivery} onCompleted={completed} />
        ) : null}
        {tab === WarehouseTab.Return ? (
          <Movement context={context} type={MovementType.Return} onCompleted={completed} />
        ) : null}
        {tab === WarehouseTab.Disposal ? (
          <Movement context={context} type={MovementType.Disposal} onCompleted={completed} />
        ) : null}
        {tab === WarehouseTab.Inventory ? (
          <InventoryTab
            context={context}
            onDone={(message) => {
              setSuccess({ message });
              refreshStatus();
            }}
          />
        ) : null}
        {tab === WarehouseTab.Report ? (
          <MovementsReport context={context} onTerm={openTerm} />
        ) : null}
        {tab === WarehouseTab.Dashboard ? <Dashboard context={context} /> : null}
        {tab === WarehouseTab.Materials ? <Materials context={context} /> : null}
      </ScrollView>
      <PdfModal title="Termo de EPI" load={term} onClose={() => setTerm(null)} />
    </View>
  );
}
