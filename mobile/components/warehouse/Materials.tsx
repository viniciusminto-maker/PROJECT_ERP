/* Materials tab (needs internet): list, search, create/edit and item photo */
import { useCallback, useState } from 'react';
import { Pressable, StyleSheet, Text, TextInput } from 'react-native';
import * as ImagePicker from 'expo-image-picker';
import { ApiErrorCode, RequestError } from '@/api/request';
import { fetchMaterials, saveMaterial, saveMaterialPhoto } from '@/api/warehouse';
import type { Material, MaterialInput, WarehouseContext } from '@/types/warehouse';
import { Notice, Button, Card, colors, shared, ButtonType } from '@/components/base';
import { MaterialForm, DEFAULT_MATERIAL_KIND } from '@/components/warehouse/MaterialForm';
import { filterMaterials, needsNetwork, nextMaterialCode } from '@/utils/warehouse';
import { useDeferredLoad } from '@/hooks/useDeferredLoad';

/** JPEG quality of the item photo */
const PHOTO_QUALITY = 0.7;
/** most materials listed at once */
const LIST_LIMIT = 100;
/**
 * Fallback for servers that do not send the CA_OUTSIDE_OFFICIAL_BASE code yet (they may send another, generic code
 * with this text): the text of their answer. Remove once every server in the field sends the code.
 */
const CA_OUTSIDE_OFFICIAL_BASE_TEXT = /fora da base oficial/i;

/** the server refused the CA because it is not in the official base: the material is saved again with manualCa */
const isCaOutsideOfficialBase = (error: unknown): boolean =>
  (error instanceof RequestError && error.code === ApiErrorCode.CaOutsideOfficialBase) ||
  (error instanceof Error && CA_OUTSIDE_OFFICIAL_BASE_TEXT.test(error.message));

export function Materials({ context }: { context: WarehouseContext }) {
  const [list, setList] = useState<Material[]>([]);
  const [search, setSearch] = useState('');
  const [edit, setEdit] = useState<Partial<Material> | null>(null);
  const [message, setMessage] = useState('');
  const load = useCallback(() => {
    fetchMaterials(context)
      .then((materials) => {
        setList(materials);
        setMessage('');
      })
      .catch((error) => setMessage(needsNetwork(error)));
  }, [context]);
  useDeferredLoad(load);

  async function save() {
    if (!edit?.description?.trim()) return setMessage('Informe a descrição.');
    const input: MaterialInput = {
      code: edit.code,
      description: edit.description.trim(),
      kind: edit.kind || DEFAULT_MATERIAL_KIND,
      ca: edit.ca || null,
      exchangeDays: edit.exchangeDays ?? null,
      minimumStock: edit.minimumStock ?? null,
      tracksStock: edit.tracksStock !== false,
      active: true,
    };
    try {
      try {
        await saveMaterial(context, edit.id, input);
      } catch (error) {
        if (!isCaOutsideOfficialBase(error)) throw error;
        await saveMaterial(context, edit.id, { ...input, manualCa: true });
      }
      setEdit(null);
      load();
    } catch (error) {
      setMessage(needsNetwork(error));
    }
  }

  async function photo() {
    if (!edit?.id) return;
    const permission = await ImagePicker.requestCameraPermissionsAsync();
    if (!permission.granted) return setMessage('Sem permissão da câmera.');
    const result = await ImagePicker.launchCameraAsync({
      mediaTypes: ['images'],
      quality: PHOTO_QUALITY,
      base64: true,
    });
    const asset = result.canceled ? null : result.assets[0];
    if (!asset?.base64) return;
    try {
      await saveMaterialPhoto(context, edit.id, asset.base64);
      setMessage('');
      load();
    } catch (error) {
      setMessage(needsNetwork(error));
    }
  }

  if (edit)
    return (
      <MaterialForm edit={edit} setEdit={setEdit} message={message} onSave={save} onPhoto={photo} />
    );

  const nextCode = nextMaterialCode(list);
  return (
    <>
      <Notice text={message} />
      <TextInput
        style={shared.field}
        placeholder="Procurar"
        value={search}
        onChangeText={setSearch}
      />
      <Button
        title="Novo material"
        type={ButtonType.Outline}
        onPress={() => setEdit({ code: nextCode, kind: DEFAULT_MATERIAL_KIND, tracksStock: true })}
      />
      {filterMaterials(list, search)
        .slice(0, LIST_LIMIT)
        .map((material) => (
          <Pressable key={material.id} onPress={() => setEdit(material)}>
            <Card style={styles.card}>
              <Text style={styles.title}>
                {material.code} · {material.description}
              </Text>
              <Text style={shared.sub}>
                {material.ca ? `CA ${material.ca}${material.caExpired ? ' (vencido)' : ''} · ` : ''}
                estoque {material.stock ?? 0}
              </Text>
            </Card>
          </Pressable>
        ))}
    </>
  );
}

const styles = StyleSheet.create({
  card: { gap: 2 },
  title: { fontWeight: '700', color: colors.text },
});
