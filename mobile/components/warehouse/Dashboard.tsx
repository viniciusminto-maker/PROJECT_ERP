/* Dashboard tab (needs internet) */
import { useEffect, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { fetchDashboard } from '@/api/warehouse';
import type { DashboardTotals, WarehouseContext } from '@/types/warehouse';
import { Notice, Card, colors, shared } from '@/components/base';
import { needsNetwork } from '@/utils/warehouse';

const CARDS: [keyof DashboardTotals, string][] = [
  ['pending', 'Requisições pendentes'],
  ['overdueExchanges', 'Trocas vencidas'],
  ['upcomingExchanges', 'Trocas próximas'],
  ['expiredCa', 'CA vencido'],
  ['expiringCa', 'CA vencendo'],
  ['inUseWithExpiredCa', 'Em uso com CA vencido'],
  ['lowStock', 'Estoque baixo'],
  ['inCirculation', 'Itens em circulação'],
  ['inStock', 'Itens em estoque'],
];

export function Dashboard({ context }: { context: WarehouseContext }) {
  const [totals, setTotals] = useState<DashboardTotals | null>(null);
  const [message, setMessage] = useState('');
  useEffect(() => {
    fetchDashboard(context)
      .then(setTotals)
      .catch((error) => setMessage(needsNetwork(error)));
  }, [context]);
  return (
    <>
      <Notice text={message} />
      <View style={shared.chips}>
        {totals
          ? CARDS.map(([key, label]) => (
              <Card key={key} style={styles.card}>
                <Text style={shared.sub}>{label}</Text>
                <Text style={styles.value}>{totals[key] ?? 0}</Text>
              </Card>
            ))
          : null}
      </View>
    </>
  );
}

const styles = StyleSheet.create({
  card: { width: '47%', gap: 4 },
  value: { fontSize: 22, fontWeight: '800', color: colors.text },
});
