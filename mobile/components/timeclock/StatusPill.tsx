import { StyleSheet, Text, View } from 'react-native';

/* .status: teal (online) or yellow (offline) pill with the dot */
export function StatusPill({ online, text }: { online: boolean; text: string }) {
  return (
    <View style={[styles.status, online ? styles.statusOn : styles.statusOff]}>
      <View
        style={[
          styles.dot,
          {
            backgroundColor: online ? '#5eead4' : '#fbbf24',
            shadowColor: online ? '#10b981' : '#f59e0b',
          },
        ]}
      />
      <Text
        style={[styles.statusText, { color: online ? '#5eead4' : '#fbbf24' }]}
        numberOfLines={2}
      >
        {text}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  status: {
    flexDirection: 'row',
    alignItems: 'center',
    alignSelf: 'flex-start',
    gap: 8,
    paddingVertical: 6,
    paddingLeft: 10,
    paddingRight: 12,
    borderRadius: 99,
    marginBottom: 12,
    maxWidth: '100%',
  },
  statusOn: { backgroundColor: 'rgba(31,195,164,0.14)' },
  statusOff: { backgroundColor: 'rgba(245,158,11,0.14)' },
  dot: {
    width: 8,
    height: 8,
    borderRadius: 4,
    shadowOpacity: 0.5,
    shadowRadius: 3,
    shadowOffset: { width: 0, height: 0 },
  },
  statusText: { fontSize: 11.5, fontWeight: '600', flexShrink: 1 },
});
