/* Choose the employee: search by name/badge (network or bundle) or by face (faces on this device: works offline) */
import { useEffect, useState } from 'react';
import { Pressable, Text, TextInput, View } from 'react-native';
import { cpfCandidates, pct, recognizeLocal } from '@/services/recognition';
import { useApp } from '@/context/AppContext';
import { PhotoModal } from '@/components/face/PhotoModal';
import { Notice, Button, colors, shared, ButtonType } from '@/components/base';
import type { PpePerson, WarehouseContext } from '@/types/warehouse';
import { employees } from '@/services/ppe/warehouseService';

/** the name search starts at this many characters, after this pause in typing */
const SEARCH_MIN_CHARS = 2;
const SEARCH_DEBOUNCE_MS = 300;
/** most people offered from one face reading */
const FACE_CANDIDATES = 4;

export function PersonPicker({
  context,
  title,
  onChoose,
}: {
  context: WarehouseContext;
  title: string;
  onChoose: (person: PpePerson) => void;
}) {
  const { people } = useApp();
  const [search, setSearch] = useState('');
  const [found, setFound] = useState<PpePerson[]>([]);
  const [byFace, setByFace] = useState<{ pk: number; name: string; pct: number }[]>([]);
  const [camera, setCamera] = useState(false);
  const [message, setMessage] = useState('');

  useEffect(() => {
    if (search.trim().length < SEARCH_MIN_CHARS) return;
    const timer = setTimeout(() => {
      employees(context, search)
        .then((result) => setFound(result.data))
        .catch((error: Error) => setMessage(error.message));
    }, SEARCH_DEBOUNCE_MS);
    return () => clearTimeout(timer);
  }, [search, context]);

  return (
    <View style={{ gap: 10 }}>
      <Text style={shared.label}>{title}</Text>
      <TextInput
        style={shared.field}
        placeholder="Nome ou crachá"
        value={search}
        onChangeText={(text) => {
          setSearch(text);
          if (text.trim().length < SEARCH_MIN_CHARS) setFound([]);
        }}
        autoCorrect={false}
      />
      <Button
        title="Buscar pelo rosto"
        type={ButtonType.Outline}
        onPress={() => {
          setMessage('');
          setCamera(true);
        }}
      />
      <Notice text={message} />
      {[
        ...byFace.map((match) => ({ pk: match.pk, name: match.name, detail: match.pct + '%' })),
        ...found.map((person) => ({
          pk: person.pk,
          name: person.name,
          detail: String(person.badge ?? ''),
        })),
      ].map((row) => (
        <Pressable
          key={`${row.pk}-${row.detail}`}
          onPress={() => onChoose({ pk: row.pk, name: row.name })}
          style={{
            backgroundColor: colors.card,
            borderWidth: 1.5,
            borderColor: colors.border,
            borderRadius: 16,
            padding: 14,
            flexDirection: 'row',
            alignItems: 'center',
            justifyContent: 'space-between',
          }}
        >
          <Text style={{ fontSize: 15, fontWeight: '600', color: colors.text, flex: 1 }}>
            {row.name}
          </Text>
          <Text style={shared.sub}>{row.detail}</Text>
        </Pressable>
      ))}
      <PhotoModal
        open={camera}
        title="Quem vai receber?"
        hint="A pessoa olha para a câmera"
        onClose={(capture) => {
          setCamera(false);
          if (!capture?.descriptor) return;
          const result = recognizeLocal(capture.descriptor, people);
          const candidates = cpfCandidates(result).slice(0, FACE_CANDIDATES);
          if (!candidates.length) return setMessage('Rosto não reconhecido. Busque pelo nome.');
          const list = candidates.flatMap((person) =>
            person.employments.map((employment) => ({
              pk: Number(employment.pk),
              name: person.name,
              pct: pct(result.all.find((candidate) => candidate.person === person)?.distance ?? 1),
            })),
          );
          if (result.matched && list.length === 1 && list[0])
            return onChoose({ pk: list[0].pk, name: list[0].name });
          setByFace(list);
        }}
      />
    </View>
  );
}
