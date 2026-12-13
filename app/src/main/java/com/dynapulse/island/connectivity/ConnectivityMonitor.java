package com.dynapulse.island.connectivity;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Build;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

/**
 * Observes Android-permitted connectivity events (Bluetooth/wired audio via AudioDeviceCallback,
 * Wi-Fi & VPN via ConnectivityManager.NetworkCallback, and Hotspot broadcasts) with zero polling.
 */
public class ConnectivityMonitor {

    public enum Kind {
        BLUETOOTH,
        WIFI,
        HOTSPOT,
        VPN
    }

    public interface Listener {
        void onConnectivityEvent(Kind kind, String badge, String title, String detail);
    }

    private final Context context;
    private final Listener listener;

    private AudioManager audioManager;
    private AudioDeviceCallback audioDeviceCallback;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback wifiCallback;
    private ConnectivityManager.NetworkCallback vpnCallback;
    private BroadcastReceiver hotspotReceiver;
    private boolean started = false;
    private boolean initialWifiObserved = false;
    private boolean initialVpnObserved = false;

    public ConnectivityMonitor(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public void start() {
        if (started) return;
        started = true;
        registerAudioDeviceMonitor();
        registerWifiMonitor();
        registerVpnMonitor();
        registerHotspotMonitor();
    }

    private void registerAudioDeviceMonitor() {
        try {
            audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            audioDeviceCallback = new AudioDeviceCallback() {
                private boolean firstBatch = true;

                @Override
                public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
                    if (firstBatch) {
                        firstBatch = false;
                        return;
                    }
                    for (AudioDeviceInfo info : addedDevices) {
                        if (!info.isSink()) continue;
                        int type = info.getType();
                        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                                || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                && (type == AudioDeviceInfo.TYPE_BLE_HEADSET
                                || type == AudioDeviceInfo.TYPE_BLE_SPEAKER))) {
                            String name = info.getProductName() != null
                                    ? info.getProductName().toString().trim()
                                    : "";
                            if (TextUtils.isEmpty(name)) name = "Bluetooth Audio";
                            emit(Kind.BLUETOOTH, "Bluetooth", name, "Device connected");
                            return;
                        } else if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                                || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                                || type == AudioDeviceInfo.TYPE_USB_HEADSET) {
                            emit(Kind.BLUETOOTH, "Audio", "USB / Wired Audio", "Connected");
                            return;
                        }
                    }
                }

                @Override
                public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                    for (AudioDeviceInfo info : removedDevices) {
                        if (!info.isSink()) continue;
                        int type = info.getType();
                        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                                || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                            String name = info.getProductName() != null
                                    ? info.getProductName().toString().trim()
                                    : "Bluetooth Audio";
                            emit(Kind.BLUETOOTH, "Bluetooth", name, "Disconnected");
                            return;
                        }
                    }
                }
            };
            audioManager.registerAudioDeviceCallback(audioDeviceCallback, null);
        } catch (Throwable ignored) {
        }
    }

    private void registerWifiMonitor() {
        try {
            connectivityManager =
                    (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivityManager == null) return;
            NetworkRequest req = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build();
            wifiCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    if (!initialWifiObserved) {
                        initialWifiObserved = true;
                        return;
                    }
                    emit(Kind.WIFI, "Wi-Fi", "Wi-Fi Connected", "Wireless network ready");
                }

                @Override
                public void onLost(@NonNull Network network) {
                    initialWifiObserved = true;
                    emit(Kind.WIFI, "Wi-Fi", "Wi-Fi Disconnected", "Switched off or out of range");
                }
            };
            connectivityManager.registerNetworkCallback(req, wifiCallback);
        } catch (Throwable ignored) {
        }
    }

    private void registerVpnMonitor() {
        try {
            if (connectivityManager == null) return;
            NetworkRequest req = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build();
            vpnCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    if (!initialVpnObserved) {
                        initialVpnObserved = true;
                        return;
                    }
                    emit(Kind.VPN, "VPN", "VPN On", "Encrypted tunnel active");
                }

                @Override
                public void onLost(@NonNull Network network) {
                    initialVpnObserved = true;
                    emit(Kind.VPN, "VPN", "VPN Off", "VPN tunnel disconnected");
                }
            };
            connectivityManager.registerNetworkCallback(req, vpnCallback);
        } catch (Throwable ignored) {
        }
    }

    private void registerHotspotMonitor() {
        try {
            hotspotReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context ctx, Intent intent) {
                    if (intent == null) return;
                    int state = intent.getIntExtra("wifi_state", -1);
                    if (state == 13) {
                        emit(Kind.HOTSPOT, "Hotspot", "Hotspot On", "Sharing internet connection");
                    } else if (state == 11) {
                        emit(Kind.HOTSPOT, "Hotspot", "Hotspot Off", "Hotspot disabled");
                    }
                }
            };
            IntentFilter filter = new IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED");
            ContextCompat.registerReceiver(context, hotspotReceiver, filter, ContextCompat.RECEIVER_EXPORTED);
        } catch (Throwable ignored) {
        }
    }

    private void emit(Kind kind, String badge, String title, String detail) {
        if (listener != null) {
            listener.onConnectivityEvent(kind, badge, title, detail);
        }
    }

    public void destroy() {
        if (!started) return;
        started = false;
        if (audioManager != null && audioDeviceCallback != null) {
            try {
                audioManager.unregisterAudioDeviceCallback(audioDeviceCallback);
            } catch (Throwable ignored) {
            }
        }
        if (connectivityManager != null && wifiCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(wifiCallback);
            } catch (Throwable ignored) {
            }
        }
        if (connectivityManager != null && vpnCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(vpnCallback);
            } catch (Throwable ignored) {
            }
        }
        if (hotspotReceiver != null) {
            try {
                context.unregisterReceiver(hotspotReceiver);
            } catch (Throwable ignored) {
            }
        }
    }
}
