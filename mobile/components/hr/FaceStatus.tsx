import { Text, View } from 'react-native';
import { colors } from '@/components/base';
import { type HrPerson } from '@/utils/hr';
import { styles } from './styles';

/**
 * Registration status, telling the stored PHOTO apart from the recognition FACE (vectors): there can be a face without
 * a photo (old registrations) and a photo without a recognizable face.
 */
function status(
  person: Pick<HrPerson, 'hasFace' | 'hasDescriptor'>,
  queued = false,
): { txt: string; color: string } {
  if (queued) return { txt: 'Foto na fila', color: colors.green };
  if (person.hasFace && person.hasDescriptor) return { txt: 'Foto e rosto', color: colors.green };
  if (person.hasDescriptor) return { txt: 'Rosto sem foto', color: colors.yellow };
  if (person.hasFace) return { txt: 'Foto sem rosto', color: colors.orange };
  return { txt: 'Sem foto', color: colors.red };
}

export function FaceStatus({ p, queued }: { p: HrPerson; queued: boolean }) {
  const faceStatus = status(p, queued);
  return (
    <View style={{ alignItems: 'flex-end', gap: 4 }}>
      <View style={[styles.dot, { backgroundColor: faceStatus.color }]} />
      <Text style={{ fontSize: 11, fontWeight: '700', color: faceStatus.color }}>
        {faceStatus.txt}
      </Text>
    </View>
  );
}
