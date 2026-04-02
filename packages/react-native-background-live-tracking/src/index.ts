import { DeviceEventEmitter, EmitterSubscription, Platform } from 'react-native';
import Native from './NativeTracking';
import type { LocationPayload, TrackingStartOptions, TrackingStatus } from './types';

const EVENT_LOCATION = 'RNBackgroundLiveTracking_location';
const EVENT_STATUS = 'RNBackgroundLiveTracking_status';

export const Tracking = {
  /**
   * Start continuous background location tracking and sync to your backend.
   * Android only (this package disables iOS autolinking).
   */
  async start(options: TrackingStartOptions): Promise<void> {
    if (Platform.OS !== 'android') {
      console.warn(
        '[react-native-background-live-tracking] Tracking.start is a no-op on this platform (Android-only library).',
      );
      return;
    }
    const {
      driverId,
      interval,
      serverUrl,
      socketUrl,
      socketTransport,
      notificationTitle,
      notificationBody,
      autoStartOnBoot,
      restHeaders,
      notificationMapPreview,
      googleStaticMapsApiKey,
      pickup,
    } = options;
    if (!driverId || !serverUrl || !interval || interval < 1000) {
      throw new Error(
        'Tracking.start requires driverId, serverUrl, and interval (minimum 1000 ms).',
      );
    }
    const payload = {
      driverId,
      intervalMs: Math.floor(interval),
      serverUrl,
      socketUrl: socketUrl ?? null,
      socketTransport: socketTransport ?? null,
      notificationTitle: notificationTitle ?? 'Driver tracking',
      notificationBody:
        notificationBody ?? 'Live location is being shared in the background.',
      autoStartOnBoot: autoStartOnBoot !== false,
      restHeaders: restHeaders ?? {},
      notificationMapPreview: notificationMapPreview === true,
      googleStaticMapsApiKey: googleStaticMapsApiKey ?? '',
      pickup: pickup ?? null,
    };
    await Native.startTracking(JSON.stringify(payload));
  },

  async stop(): Promise<void> {
    if (Platform.OS !== 'android') {
      return;
    }
    await Native.stopTracking();
  },

  async isActive(): Promise<boolean> {
    if (Platform.OS !== 'android') {
      return false;
    }
    return Native.isTracking();
  },

  async getStatus(): Promise<TrackingStatus> {
    const active = await this.isActive();
    return { active };
  },

  /** Opens the screen where the user can disable battery optimization for your app (Android). */
  async openBatterySettings(): Promise<void> {
    if (Platform.OS !== 'android') {
      return;
    }
    await Native.openBatteryOptimizationSettings();
  },

  /**
   * Subscribe to location updates (same payload sent to the server).
   * Useful for showing the driver UI while the service runs.
   */
  addLocationListener(
    listener: (location: LocationPayload) => void,
  ): EmitterSubscription {
    return DeviceEventEmitter.addListener(EVENT_LOCATION, listener);
  },

  addStatusListener(
    listener: (status: TrackingStatus) => void,
  ): EmitterSubscription {
    return DeviceEventEmitter.addListener(EVENT_STATUS, listener);
  },
};

export type { LocationPayload, TrackingStartOptions, TrackingStatus };
export { EVENT_LOCATION, EVENT_STATUS };
export default Tracking;
