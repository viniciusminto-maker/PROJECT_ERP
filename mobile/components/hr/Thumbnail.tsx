import { useEffect, useState } from 'react';
import { Image, Text, View } from 'react-native';
import { fetchHrPhoto } from '@/api/hr';
import { useApp } from '@/context/AppContext';
import { colors } from '@/components/base';
import { type ManagerSession } from '@/utils/hr';
import { initials } from '@/utils/text';
import { styles } from './styles';

/** the HR thumbnail keeps its historical look: "Maria da Silva" -> "Md", "Ana" -> "A" */
const HR_THUMBNAIL_INITIALS = { singleWordLetters: 1, upperCase: false };

/** thumbnails received: only in the app memory (no photo is stored on the device); failures are not kept (retried) */
export const THUMBNAILS = new Map<string, string>();
const REQUESTING = new Set<string>();

/**
 * Photo thumbnail: asked to the server on demand, with the manager grant (96 px). No internet, no photo or refused by
 * the server: the initials. The face sync still carries no photo (N6).
 */
export function Thumbnail({
  name,
  pk,
  has,
  session,
}: {
  name: string;
  pk?: string;
  has?: boolean;
  session?: ManagerSession;
}) {
  const { api } = useApp();
  const key = pk ?? '';
  const [photo, setPhoto] = useState<string | null>(() =>
    key ? (THUMBNAILS.get(key) ?? null) : null,
  );
  useEffect(() => {
    if (!key || !has || !session?.online || !api) return;
    if (THUMBNAILS.has(key) || REQUESTING.has(key)) return;
    let alive = true;
    REQUESTING.add(key);
    fetchHrPhoto(api, session.grant, key)
      .then((received) => {
        if (!received) return;
        THUMBNAILS.set(key, received);
        if (alive) setPhoto(received);
      })
      .catch(() => {
        /* no photo, no internet or refused: keeps the initials and tries again when the row shows up again */
      })
      .finally(() => REQUESTING.delete(key));
    return () => {
      alive = false;
    };
  }, [key, has, session, api]);
  const show = photo ?? (key ? THUMBNAILS.get(key) : undefined);
  if (show) return <Image source={{ uri: show }} style={styles.thumb} />;
  return (
    <View style={[styles.thumb, { alignItems: 'center', justifyContent: 'center' }]}>
      <Text style={{ fontWeight: '800', color: colors.muted }}>
        {initials(name, HR_THUMBNAIL_INITIALS)}
      </Text>
    </View>
  );
}
