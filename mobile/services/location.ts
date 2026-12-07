/* Punch location: only with the permission already granted and waiting at most LOCATION_TIMEOUT_MS; without it the punch counts the same. */
import * as Location from 'expo-location';
import { SECOND_MS } from '@/constants/time';
import type { Geo } from '@/types/punch';

const LOCATION_TIMEOUT_MS = 4 * SECOND_MS;

export async function punchLocation(): Promise<Geo | null> {
  let geo: Geo | null = null;
  try {
    const permission = await Location.getForegroundPermissionsAsync();
    if (permission.granted) {
      const position = await Promise.race([
        Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.High }),
        new Promise<null>((resolve) => setTimeout(() => resolve(null), LOCATION_TIMEOUT_MS)),
      ]);
      if (position)
        geo = {
          lat: position.coords.latitude,
          lng: position.coords.longitude,
          accuracy: position.coords.accuracy ?? null,
        };
    }
  } catch {
    /* no location: the punch counts without it */
  }
  return geo;
}
