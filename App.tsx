/**
 * Example driver app — Android background live tracking.
 */

import { useEffect, useState } from 'react';
import {
  Alert,
  PermissionsAndroid,
  Platform,
  Pressable,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  useColorScheme,
  View,
} from 'react-native';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import {
  Tracking,
  type LocationPayload,
} from 'react-native-background-live-tracking';

const SAMPLE_REST_URL = 'https://httpbin.org/post';

/**
 * Optional: set a Google Static Maps API key to show a map *image* in the expanded notification.
 * Android cannot embed a live MapView in notifications (unlike iOS Live Activities).
 */
const GOOGLE_STATIC_MAPS_API_KEY = '';

async function ensureAndroidPermissions(): Promise<boolean> {
  if (Platform.OS !== 'android') {
    return false;
  }
  const fine = await PermissionsAndroid.request(
    PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION,
  );
  if (fine !== PermissionsAndroid.RESULTS.GRANTED) {
    Alert.alert('Permission', 'Fine location is required for tracking.');
    return false;
  }
  if (Platform.Version >= 29) {
    const bg = await PermissionsAndroid.request(
      PermissionsAndroid.PERMISSIONS.ACCESS_BACKGROUND_LOCATION,
    );
    if (bg !== PermissionsAndroid.RESULTS.GRANTED) {
      Alert.alert(
        'Permission',
        'Background location is required so tracking continues when the app is closed.',
      );
      return false;
    }
  }
  if (Platform.Version >= 33) {
    const notif = await PermissionsAndroid.request(
      PermissionsAndroid.PERMISSIONS.POST_NOTIFICATIONS,
    );
    if (notif !== PermissionsAndroid.RESULTS.GRANTED) {
      Alert.alert(
        'Permission',
        'Notification permission is required for the foreground service.',
      );
      return false;
    }
  }
  return true;
}

function App() {
  const isDark = useColorScheme() === 'dark';

  return (
    <SafeAreaProvider>
      <StatusBar barStyle={isDark ? 'light-content' : 'dark-content'} />
      <DriverTrackingDemo />
    </SafeAreaProvider>
  );
}

function DriverTrackingDemo() {
  const [active, setActive] = useState(false);
  const [last, setLast] = useState<LocationPayload | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Tracking.isActive().then(setActive);
    const s1 = Tracking.addStatusListener(({ active: a }) => setActive(a));
    const s2 = Tracking.addLocationListener((loc) => setLast(loc));
    return () => {
      s1.remove();
      s2.remove();
    };
  }, []);

  const onStart = async () => {
    setError(null);
    const ok = await ensureAndroidPermissions();
    if (!ok) {
      return;
    }
    try {
      await Tracking.start({
        driverId: 'demo-driver-1',
        interval: 5000,
        serverUrl: SAMPLE_REST_URL,
        notificationTitle: 'Driver En Route',
        notificationBody: 'Live location is active',
        autoStartOnBoot: true,
        ...(GOOGLE_STATIC_MAPS_API_KEY
          ? {
              notificationMapPreview: true,
              googleStaticMapsApiKey: GOOGLE_STATIC_MAPS_API_KEY,
            }
          : {}),
      });
    } catch (e: unknown) {
      const msg = e instanceof Error ? e.message : String(e);
      setError(msg);
      Alert.alert('Start failed', msg);
    }
  };

  const onStop = async () => {
    setError(null);
    try {
      await Tracking.stop();
    } catch (e: unknown) {
      const msg = e instanceof Error ? e.message : String(e);
      setError(msg);
    }
  };

  return (
    <ScrollView contentContainerStyle={styles.scroll}>
      <Text style={styles.title}>Background live tracking</Text>
      <Text style={styles.sub}>
        Android foreground service — continues after the app is swiped away if
        background location is granted.
      </Text>
      <Text style={styles.status}>Status: {active ? 'tracking' : 'stopped'}</Text>
      {error ? <Text style={styles.error}>{error}</Text> : null}
      <Pressable style={styles.btn} onPress={onStart}>
        <Text style={styles.btnText}>Start tracking</Text>
      </Pressable>
      <Pressable style={[styles.btn, styles.btnSecondary]} onPress={onStop}>
        <Text style={styles.btnText}>Stop</Text>
      </Pressable>
      <Pressable
        style={[styles.btn, styles.btnSecondary]}
        onPress={() => Tracking.openBatterySettings()}
      >
        <Text style={styles.btnText}>Battery optimization</Text>
      </Pressable>
      <Text style={styles.label}>Last fix (also sent to server)</Text>
      <Text style={styles.mono}>
        {last
          ? JSON.stringify(last, null, 2)
          : 'No location yet — start tracking and wait for GPS.'}
      </Text>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  scroll: {
    padding: 20,
    paddingTop: 56,
  },
  title: {
    fontSize: 22,
    fontWeight: '600',
    marginBottom: 8,
  },
  sub: {
    fontSize: 15,
    opacity: 0.8,
    marginBottom: 16,
    lineHeight: 22,
  },
  status: {
    fontSize: 16,
    marginBottom: 12,
  },
  error: {
    color: '#c00',
    marginBottom: 12,
  },
  btn: {
    backgroundColor: '#2563eb',
    padding: 14,
    borderRadius: 10,
    marginBottom: 10,
    alignItems: 'center',
  },
  btnSecondary: {
    backgroundColor: '#64748b',
  },
  btnText: {
    color: '#fff',
    fontSize: 16,
    fontWeight: '600',
  },
  label: {
    marginTop: 20,
    fontSize: 14,
    fontWeight: '600',
  },
  mono: {
    marginTop: 8,
    fontFamily: Platform.OS === 'ios' ? 'Menlo' : 'monospace',
    fontSize: 12,
    lineHeight: 18,
  },
});

export default App;
