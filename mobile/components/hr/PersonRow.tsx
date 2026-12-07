/* Row of the employee list (.fc-cel): thumbnail, name, badge/role and the registration status. */
import { Pressable, Text, View } from 'react-native';
import { colors, shared } from '@/components/base';
import { type HrPerson, type ManagerSession } from '@/utils/hr';
import { FaceStatus } from './FaceStatus';
import { Thumbnail } from './Thumbnail';
import { styles } from './styles';

export function PersonRow({
  p,
  session,
  queued,
  onPress,
}: {
  p: HrPerson;
  session: ManagerSession;
  queued: boolean;
  onPress: () => void;
}) {
  return (
    <Pressable onPress={onPress} style={styles.row} accessibilityRole="button">
      <Thumbnail name={p.name} pk={p.id} has={!!p.hasFace} session={session} />
      <View style={{ flex: 1 }}>
        <Text style={{ fontSize: 15, fontWeight: '700', color: colors.text }}>{p.name}</Text>
        <Text style={shared.sub}>
          Crachá {p.badge}
          {p.role ? ' · ' + p.role : ''}
        </Text>
      </View>
      <FaceStatus p={p} queued={queued} />
    </Pressable>
  );
}
