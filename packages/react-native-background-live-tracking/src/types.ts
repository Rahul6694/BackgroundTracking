export type SocketTransport = 'rest' | 'websocket' | 'socket.io';

export type TrackingStartOptions = {
  driverId: string;
  interval: number;
  serverUrl: string;
  socketUrl?: string;
  /** How to use socketUrl when provided. Default: 'socket.io' if URL path suggests it, else 'websocket'. */
  socketTransport?: SocketTransport;
  /** Shown in the ongoing notification. */
  notificationTitle?: string;
  /** Shown in the ongoing notification body. */
  notificationBody?: string;
  /** Restart tracking after device reboot if it was active. Default true. */
  autoStartOnBoot?: boolean;
  /** Extra headers for REST POST (JSON string map). */
  restHeaders?: Record<string, string>;
  /**
   * Show a map image in the expanded notification (Android only). This is **not** a live MapView:
   * it uses the Google Static Maps API, so you need a key and it refreshes on an interval (see README).
   */
  notificationMapPreview?: boolean;
  /** Google Cloud API key with Static Maps API enabled (billing). */
  googleStaticMapsApiKey?: string;
  /** Optional green “pickup” marker on the static map preview. */
  pickup?: { latitude: number; longitude: number };
};

export type TrackingStatus = {
  active: boolean;
};

export type LocationPayload = {
  latitude: number;
  longitude: number;
  timestamp: number;
  driverId: string;
  accuracy?: number;
  speed?: number;
  bearing?: number;
};
