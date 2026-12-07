/* Create / edit one material (Materials tab, needs internet) */
import { StyleSheet, Switch, Text, TextInput, View } from 'react-native';
import type { Material } from '@/types/warehouse';
import { Notice, Button, Card, colors, shared, ButtonType } from '@/components/base';
import { ChipGroup } from '@/components/ChipGroup';

/** material kinds (server codes, shown as is) */
const MATERIAL_KINDS = ['EPI', 'UNIFORME', 'FERRAMENTA', 'MATERIAL'] as const;
export const DEFAULT_MATERIAL_KIND = MATERIAL_KINDS[0];
const KIND_OPTIONS = MATERIAL_KINDS.map((kind) => ({ value: kind as string, label: kind }));

const numberOrNull = (text: string) => (text ? Number(text) : null);
const textOf = (value: number | null | undefined) => (value != null ? String(value) : '');

export function MaterialForm({
  edit,
  setEdit,
  message,
  onSave,
  onPhoto,
}: {
  edit: Partial<Material>;
  setEdit: (material: Partial<Material> | null) => void;
  message: string;
  onSave: () => void;
  onPhoto: () => void;
}) {
  return (
    <Card style={styles.card}>
      <Text style={styles.title}>{edit.id ? 'Editar material' : 'Novo material'}</Text>
      <TextInput
        style={shared.field}
        placeholder="Código"
        value={edit.code ?? ''}
        onChangeText={(code) => setEdit({ ...edit, code })}
      />
      <TextInput
        style={shared.field}
        placeholder="CA"
        value={edit.ca ?? ''}
        onChangeText={(ca) => setEdit({ ...edit, ca })}
        keyboardType="number-pad"
      />
      <TextInput
        style={shared.field}
        placeholder="Descrição"
        value={edit.description ?? ''}
        onChangeText={(description) => setEdit({ ...edit, description })}
      />
      <ChipGroup
        options={KIND_OPTIONS}
        value={edit.kind || DEFAULT_MATERIAL_KIND}
        onChange={(kind) => setEdit({ ...edit, kind })}
      />
      <TextInput
        style={shared.field}
        placeholder="Troca a cada (dias)"
        keyboardType="number-pad"
        value={textOf(edit.exchangeDays)}
        onChangeText={(text) => setEdit({ ...edit, exchangeDays: numberOrNull(text) })}
      />
      <TextInput
        style={shared.field}
        placeholder="Estoque mínimo"
        keyboardType="number-pad"
        value={textOf(edit.minimumStock)}
        onChangeText={(text) => setEdit({ ...edit, minimumStock: numberOrNull(text) })}
      />
      <View style={styles.switchRow}>
        <Text style={styles.switchLabel}>Controla estoque</Text>
        <Switch
          trackColor={{ true: colors.primary, false: colors.border2 }}
          value={edit.tracksStock !== false}
          onValueChange={(tracksStock) => setEdit({ ...edit, tracksStock })}
        />
      </View>
      <Notice text={message} />
      <Button title="Salvar" onPress={onSave} />
      {edit.id ? (
        <Button title="Foto do item (câmera)" type={ButtonType.Outline} onPress={onPhoto} />
      ) : null}
      <Button title="Voltar" type={ButtonType.Outline} onPress={() => setEdit(null)} />
    </Card>
  );
}

const styles = StyleSheet.create({
  card: { gap: 8 },
  title: { fontSize: 16, fontWeight: '800', color: colors.title },
  switchRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  switchLabel: { color: colors.text },
});
