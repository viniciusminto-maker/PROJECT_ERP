/* Inventory tab: counts per warehouse (works offline: goes to the queue) */
import { useEffect, useState } from 'react';
import { StyleSheet, Text, TextInput, View } from 'react-native';
import * as warehouseService from '@/services/ppe/warehouseService';
import type { InventoryItem, Warehouse, WarehouseContext } from '@/types/warehouse';
import { Notice, Button, colors, shared } from '@/components/base';
import { ChipGroup } from '@/components/ChipGroup';
import { styles as warehouseStyles } from '@/components/warehouse/styles';
import { errorMessage } from '@/utils/errors';
import { countedEntries, hasInvalidCount } from '@/utils/warehouse';

export function InventoryTab({
  context,
  onDone,
}: {
  context: WarehouseContext;
  onDone: (message: string) => void;
}) {
  const [warehouses, setWarehouses] = useState<Warehouse[]>([]);
  const [warehouse, setWarehouse] = useState('');
  const [items, setItems] = useState<InventoryItem[]>([]);
  const [counted, setCounted] = useState<Record<number, string>>({});
  const [message, setMessage] = useState('');

  useEffect(() => {
    warehouseService
      .support(context)
      .then((result) => {
        const actives = result.data.warehouses.filter((item) => item.active !== false);
        setWarehouses(actives);
        if (actives.length === 1 && actives[0]) setWarehouse(actives[0].code);
      })
      .catch((error: Error) => setMessage(error.message));
  }, [context]);
  useEffect(() => {
    if (!warehouse) return;
    warehouseService
      .inventory(context, warehouse)
      .then((result) => setItems(result.data.items))
      .catch((error: Error) => setMessage(error.message));
  }, [context, warehouse]);

  async function save() {
    const counts = countedEntries(counted);
    if (!counts.length)
      return setMessage('Digite a contagem de pelo menos um item (em branco = não mexe).');
    if (hasInvalidCount(counts)) return setMessage('Contagem inválida.');
    try {
      onDone((await warehouseService.saveInventory(context, warehouse, counts)).data);
      setCounted({});
    } catch (error) {
      setMessage(errorMessage(error));
    }
  }

  return (
    <>
      <ChipGroup
        options={warehouses.map((item) => ({ value: item.code, label: item.description }))}
        value={warehouse}
        onChange={setWarehouse}
      />
      {items.map((item) => {
        const typed = counted[item.id] ?? '';
        const difference =
          typed.trim() === '' ? null : Number(typed.replace(',', '.')) - item.quantity;
        return (
          <View key={item.id} style={warehouseStyles.item}>
            <View style={styles.grow}>
              <Text style={styles.description}>{item.description}</Text>
              <Text style={shared.sub}>
                sistema: {item.quantity}
                {difference != null && Number.isFinite(difference)
                  ? ` · diferença ${difference > 0 ? '+' : ''}${difference}`
                  : ''}
              </Text>
            </View>
            <TextInput
              style={[shared.field, styles.countField]}
              keyboardType="numeric"
              value={typed}
              onChangeText={(text) => setCounted({ ...counted, [item.id]: text })}
              placeholder="—"
            />
          </View>
        );
      })}
      <Notice text={message} />
      {warehouse ? <Button title="Gravar inventário" onPress={save} /> : null}
    </>
  );
}

const styles = StyleSheet.create({
  grow: { flex: 1 },
  description: { fontSize: 15, fontWeight: '600', color: colors.text },
  countField: { width: 80, textAlign: 'center' },
});
