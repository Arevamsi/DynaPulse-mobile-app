package com.dynapulse.island.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.text.TextUtils;

/**
 * Observes Android volume and ringer mode changes immediately via broadcasts and ContentObserver
 * (zero polling), supports multi-stream AudioManager adjustments, and detects active audio output.
 */
public class VolumeBroadcastReceiver extends BroadcastReceiver {

    public static final String ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION";
    private static final String EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE";

    public interface VolumeListener {
        void onVolumeChanged(int streamType, int percent, boolean muted);
        void onRingerModeChanged(int ringerMode, String label);
    }

    public static final class VolumeContentObserver extends ContentObserver {
        private final Context context;
        private final VolumeListener listener;
        private int lastMusicPercent;

        public VolumeContentObserver(Handler handler, Context context, VolumeListener listener) {
            super(handler);
            this.context = context.getApplicationContext();
            this.listener = listener;
            this.lastMusicPercent = getStreamVolumePercent(this.context, AudioManager.STREAM_MUSIC);
        }

        @Override
        public void onChange(boolean selfChange) {
            int p = getStreamVolumePercent(context, AudioManager.STREAM_MUSIC);
            if (p != lastMusicPercent && p >= 0) {
                lastMusicPercent = p;
                if (listener != null) {
                    listener.onVolumeChanged(AudioManager.STREAM_MUSIC, p, p == 0);
                }
            }
        }
    }

    private final VolumeListener listener;
    private int lastPercent = -1;
    private int lastStream = AudioManager.STREAM_MUSIC;
    private int lastRingerMode = -1;

    public VolumeBroadcastReceiver(VolumeListener listener) {
        this.listener = listener;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || listener == null) {
            return;
        }
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) {
            return;
        }
        String action = intent.getAction();
        if (AudioManager.RINGER_MODE_CHANGED_ACTION.equals(action)) {
            int mode = am.getRingerMode();
            if (mode != lastRingerMode) {
                lastRingerMode = mode;
                listener.onRingerModeChanged(mode, getRingerToastText(mode));
            }
            return;
        }
        if (!ACTION_VOLUME_CHANGED.equals(action)) {
            return;
        }
        int streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC);
        if (streamType != AudioManager.STREAM_MUSIC
                && streamType != AudioManager.STREAM_RING
                && streamType != AudioManager.STREAM_NOTIFICATION
                && streamType != AudioManager.STREAM_ALARM) {
            return;
        }
        int current = am.getStreamVolume(streamType);
        int max = Math.max(1, am.getStreamMaxVolume(streamType));
        int percent = Math.round((current * 100f) / max);
        boolean muted = current == 0 || am.isStreamMute(streamType);

        if (percent != lastPercent || streamType != lastStream || muted) {
            lastPercent = percent;
            lastStream = streamType;
            listener.onVolumeChanged(streamType, percent, muted);
        }
    }

    public static int getStreamVolume(Context context, int streamType) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        return am != null ? am.getStreamVolume(streamType) : 0;
    }

    public static int getStreamMaxVolume(Context context, int streamType) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        return am != null ? Math.max(1, am.getStreamMaxVolume(streamType)) : 15;
    }

    public static int getStreamVolumePercent(Context context, int streamType) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return -1;
        int current = am.getStreamVolume(streamType);
        int max = Math.max(1, am.getStreamMaxVolume(streamType));
        return Math.round((current * 100f) / max);
    }

    public static void setStreamVolumePercent(Context context, int streamType, int percent) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        int max = Math.max(1, am.getStreamMaxVolume(streamType));
        int clamped = Math.max(0, Math.min(100, percent));
        int targetIndex = Math.round((clamped / 100f) * max);
        try {
            am.setStreamVolume(streamType, targetIndex, 0);
        } catch (SecurityException ignored) {
        }
    }

    public static void setStreamVolumeIndex(Context context, int streamType, int index) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        int max = Math.max(1, am.getStreamMaxVolume(streamType));
        int clamped = Math.max(0, Math.min(max, index));
        try {
            am.setStreamVolume(streamType, clamped, 0);
        } catch (SecurityException ignored) {
        }
    }

    public static int getRingerMode(Context context) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        return am != null ? am.getRingerMode() : AudioManager.RINGER_MODE_NORMAL;
    }

    public static void setRingerMode(Context context, int mode) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        try {
            am.setRingerMode(mode);
        } catch (SecurityException ignored) {
        }
    }

    public static int cycleRingerMode(Context context) {
        int cur = getRingerMode(context);
        int next = AudioManager.RINGER_MODE_NORMAL;
        if (cur == AudioManager.RINGER_MODE_NORMAL) {
            next = AudioManager.RINGER_MODE_VIBRATE;
        } else if (cur == AudioManager.RINGER_MODE_VIBRATE) {
            next = AudioManager.RINGER_MODE_SILENT;
        }
        setRingerMode(context, next);
        return getRingerMode(context);
    }

    public static String getRingerModeShortLabel(int mode) {
        if (mode == AudioManager.RINGER_MODE_VIBRATE) return "VIBRATE";
        if (mode == AudioManager.RINGER_MODE_SILENT) return "SILENT";
        return "NORMAL";
    }

    public static String getRingerToastText(int mode) {
        if (mode == AudioManager.RINGER_MODE_VIBRATE) return "Vibrate mode is on";
        if (mode == AudioManager.RINGER_MODE_SILENT) return "Silent mode is on";
        return "Silent mode is off";
    }

    public static String getStreamLabel(int streamType) {
        if (streamType == AudioManager.STREAM_RING) return "Ring";
        if (streamType == AudioManager.STREAM_NOTIFICATION) return "Notification";
        if (streamType == AudioManager.STREAM_ALARM) return "Alarm";
        return "Media";
    }

    public static String getActiveOutputName(Context context) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return "Phone speaker";
        try {
            AudioDeviceInfo[] outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
            for (AudioDeviceInfo info : outputs) {
                int t = info.getType();
                if (t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                        || t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                        || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        && (t == AudioDeviceInfo.TYPE_BLE_HEADSET || t == AudioDeviceInfo.TYPE_BLE_SPEAKER))) {
                    String name = info.getProductName() != null ? info.getProductName().toString().trim() : "";
                    return !TextUtils.isEmpty(name) ? name : "Bluetooth audio";
                }
                if (t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                        || t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                        || t == AudioDeviceInfo.TYPE_USB_HEADSET) {
                    return "Wired headphones";
                }
            }
        } catch (Throwable ignored) {
        }
        return "Phone speaker";
    }
}
