import { NativeModules, Platform } from 'react-native';

type NativeApi = {
  startTracking: (configJson: string) => Promise<void>;
  stopTracking: () => Promise<void>;
  isTracking: () => Promise<boolean>;
  openBatteryOptimizationSettings: () => Promise<void>;
};

const LINKING_ERROR =
  "The package 'react-native-background-live-tracking' doesn't seem to be linked. Make sure: \n\n" +
  Platform.select({ android: '- You rebuilt the app after installing the package.\n', default: '' }) +
  '- You are not using Expo Go (native modules require a dev build).\n';

const Native: NativeApi = NativeModules.RNBackgroundLiveTracking
  ? NativeModules.RNBackgroundLiveTracking
  : new Proxy(
      {},
      {
        get() {
          throw new Error(LINKING_ERROR);
        },
      },
    ) as NativeApi;

export default Native;
