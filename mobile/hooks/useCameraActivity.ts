/*
 * PUNCH: the camera is on only while the screen is open and the app is in the foreground (in the background it releases
 * the camera); asks for the camera and location permissions on open.
 */
import { useCallback, useEffect } from 'react';
import { AppState, type AppStateStatus } from 'react-native';
import { type PermissionResponse } from 'expo-camera';
import * as Location from 'expo-location';
import { useFocusEffect } from 'expo-router';

interface CameraActivityDeps {
  /** screen focused: turns the camera on; returns what to do when leaving the screen */
  onFocus: () => () => void;
  /** app went to the foreground / background */
  onAppState: (st: AppStateStatus) => void;
  permission: PermissionResponse | null;
  requestPermission: () => unknown;
}

export function useCameraActivity({
  onFocus,
  onAppState,
  permission,
  requestPermission,
}: CameraActivityDeps): void {
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useFocusEffect(useCallback(() => onFocus(), []));
  useEffect(() => {
    const subscription = AppState.addEventListener('change', (st) => onAppState(st));
    return () => subscription.remove();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  useEffect(() => {
    if (permission && !permission.granted && permission.canAskAgain) requestPermission();
  }, [permission, requestPermission]);
  useEffect(() => {
    Location.requestForegroundPermissionsAsync().catch(() => {});
  }, []);
}
