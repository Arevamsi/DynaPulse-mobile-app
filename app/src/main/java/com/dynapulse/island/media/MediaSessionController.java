package com.dynapulse.island.media;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;

import com.dynapulse.island.service.DynaNotificationListenerService;

import java.util.List;

/**
 * Observes active Android MediaSessions (Spotify, YouTube Music, local players, etc.),
 * computes live elapsed/remaining progress, and performs transport + seek controls.
 */
public class MediaSessionController {

    public interface MediaListener {
        void onMediaStateChanged(
                boolean hasSession,
                boolean isPlaying,
                String title,
                String artist,
                String packageName,
                Bitmap albumArt,
                long positionMs,
                long durationMs,
                boolean canSkipNext,
                boolean canSkipPrev,
                boolean canSeek
        );

        void onMediaProgressUpdated(long positionMs, long durationMs);
    }

    private final Context context;
    private final ComponentName listenerComponent;
    private final MediaListener mediaListener;
    private final Handler progressHandler = new Handler(Looper.getMainLooper());

    private MediaSessionManager sessionManager;
    private MediaController activeController;
    private boolean registered = false;
    private boolean progressTrackingEnabled = false;

    private long basePositionMs = 0L;
    private long lastPositionUpdateTimeMs = 0L;
    private float playbackSpeed = 1.0f;
    private long durationMs = 0L;
    private boolean isPlaying = false;

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            if (!progressTrackingEnabled || !isPlaying || activeController == null) {
                return;
            }
            if (mediaListener != null) {
                mediaListener.onMediaProgressUpdated(getEstimatedPositionMs(), durationMs);
            }
            progressHandler.postDelayed(this, 1000L);
        }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChangedListener =
            this::bindTopSession;

    private final MediaController.Callback controllerCallback = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState state) {
            emitCurrentMedia();
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            emitCurrentMedia();
        }

        @Override
        public void onSessionDestroyed() {
            unbindActiveController();
            refreshSessions();
        }
    };

    public MediaSessionController(Context context, MediaListener mediaListener) {
        this.context = context.getApplicationContext();
        this.listenerComponent = new ComponentName(this.context, DynaNotificationListenerService.class);
        this.mediaListener = mediaListener;
        this.sessionManager = (MediaSessionManager) this.context.getSystemService(Context.MEDIA_SESSION_SERVICE);
    }

    public void start() {
        if (sessionManager == null || registered) {
            return;
        }
        try {
            sessionManager.addOnActiveSessionsChangedListener(sessionsChangedListener, listenerComponent);
            registered = true;
            refreshSessions();
        } catch (SecurityException e) {
            registered = false;
            emitEmpty();
        }
    }

    public void setProgressTrackingEnabled(boolean enabled) {
        this.progressTrackingEnabled = enabled;
        progressHandler.removeCallbacks(progressTicker);
        if (enabled && isPlaying && activeController != null) {
            progressHandler.post(progressTicker);
        }
    }

    public void refreshSessions() {
        if (sessionManager == null) {
            emitEmpty();
            return;
        }
        try {
            List<MediaController> controllers = sessionManager.getActiveSessions(listenerComponent);
            bindTopSession(controllers);
        } catch (SecurityException e) {
            emitEmpty();
        }
    }

    private void bindTopSession(List<MediaController> controllers) {
        MediaController selected = pickBestController(controllers);
        if (selected == null) {
            unbindActiveController();
            emitEmpty();
            return;
        }
        if (activeController != null && activeController.getSessionToken().equals(selected.getSessionToken())) {
            emitCurrentMedia();
            return;
        }
        unbindActiveController();
        activeController = selected;
        try {
            activeController.registerCallback(controllerCallback);
        } catch (Throwable ignored) {
            activeController = null;
            emitEmpty();
            return;
        }
        emitCurrentMedia();
    }

    private MediaController pickBestController(List<MediaController> controllers) {
        if (controllers == null || controllers.isEmpty()) {
            return null;
        }
        MediaController pausedCandidate = null;
        for (MediaController mc : controllers) {
            if (mc == null) continue;
            PlaybackState ps = mc.getPlaybackState();
            int state = ps != null ? ps.getState() : PlaybackState.STATE_NONE;
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                return mc;
            }
            if (pausedCandidate == null && (state == PlaybackState.STATE_PAUSED || mc.getMetadata() != null)) {
                pausedCandidate = mc;
            }
        }
        return pausedCandidate != null ? pausedCandidate : controllers.get(0);
    }

    private void emitCurrentMedia() {
        if (activeController == null) {
            emitEmpty();
            return;
        }
        try {
            MediaMetadata metadata = activeController.getMetadata();
            PlaybackState state = activeController.getPlaybackState();

            String title = "";
            String artist = "";
            Bitmap art = null;
            durationMs = 0L;

            if (metadata != null) {
                title = safeString(metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
                if (TextUtils.isEmpty(title)) {
                    title = safeString(metadata.getString(MediaMetadata.METADATA_KEY_TITLE));
                }
                artist = safeString(metadata.getString(MediaMetadata.METADATA_KEY_ARTIST));
                if (TextUtils.isEmpty(artist)) {
                    artist = safeString(metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST));
                }
                durationMs = Math.max(0L, metadata.getLong(MediaMetadata.METADATA_KEY_DURATION));
                Bitmap rawArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (rawArt == null) {
                    rawArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
                }
                if (rawArt == null) {
                    rawArt = metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                }
                if (rawArt != null && !rawArt.isRecycled()) {
                    art = scaleBitmap(rawArt, 160);
                }
            }

            int pbState = state != null ? state.getState() : PlaybackState.STATE_NONE;
            isPlaying = pbState == PlaybackState.STATE_PLAYING || pbState == PlaybackState.STATE_BUFFERING;
            basePositionMs = state != null ? Math.max(0L, state.getPosition()) : 0L;
            lastPositionUpdateTimeMs = state != null ? state.getLastPositionUpdateTime() : 0L;
            playbackSpeed = state != null ? Math.max(0f, state.getPlaybackSpeed()) : 1.0f;

            long actions = state != null ? state.getActions() : 0L;
            boolean canNext = (actions & PlaybackState.ACTION_SKIP_TO_NEXT) != 0 || actions == 0;
            boolean canPrev = (actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0 || actions == 0;
            boolean canSeek = durationMs > 0 && ((actions & PlaybackState.ACTION_SEEK_TO) != 0 || actions == 0);

            if (TextUtils.isEmpty(title) && !isPlaying) {
                emitEmpty();
                return;
            }
            if (TextUtils.isEmpty(title)) {
                title = "Now Playing";
            }

            progressHandler.removeCallbacks(progressTicker);
            if (progressTrackingEnabled && isPlaying) {
                progressHandler.postDelayed(progressTicker, 1000L);
            }

            if (mediaListener != null) {
                mediaListener.onMediaStateChanged(
                        true,
                        isPlaying,
                        title,
                        artist,
                        activeController.getPackageName(),
                        art,
                        getEstimatedPositionMs(),
                        durationMs,
                        canNext,
                        canPrev,
                        canSeek
                );
            }
        } catch (Throwable ignored) {
            emitEmpty();
        }
    }

    public long getEstimatedPositionMs() {
        if (!isPlaying || lastPositionUpdateTimeMs <= 0L) {
            return clampPosition(basePositionMs);
        }
        long elapsed = Math.max(0L, SystemClock.elapsedRealtime() - lastPositionUpdateTimeMs);
        long computed = basePositionMs + Math.round(elapsed * (playbackSpeed > 0f ? playbackSpeed : 1f));
        return clampPosition(computed);
    }

    private long clampPosition(long pos) {
        if (pos < 0L) return 0L;
        if (durationMs > 0L && pos > durationMs) return durationMs;
        return pos;
    }

    private void emitEmpty() {
        isPlaying = false;
        durationMs = 0L;
        basePositionMs = 0L;
        progressHandler.removeCallbacks(progressTicker);
        if (mediaListener != null) {
            mediaListener.onMediaStateChanged(false, false, "", "", "", null, 0L, 0L, false, false, false);
        }
    }

    public void playPause() {
        if (activeController == null) return;
        try {
            PlaybackState ps = activeController.getPlaybackState();
            int state = ps != null ? ps.getState() : PlaybackState.STATE_NONE;
            if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING) {
                activeController.getTransportControls().pause();
            } else {
                activeController.getTransportControls().play();
            }
        } catch (Throwable ignored) {
        }
    }

    public void skipToNext() {
        if (activeController == null) return;
        try {
            activeController.getTransportControls().skipToNext();
        } catch (Throwable ignored) {
        }
    }

    public void skipToPrevious() {
        if (activeController == null) return;
        try {
            activeController.getTransportControls().skipToPrevious();
        } catch (Throwable ignored) {
        }
    }

    public void seekTo(long positionMs) {
        if (activeController == null) return;
        try {
            activeController.getTransportControls().seekTo(Math.max(0L, positionMs));
            basePositionMs = Math.max(0L, positionMs);
            lastPositionUpdateTimeMs = SystemClock.elapsedRealtime();
        } catch (Throwable ignored) {
        }
    }

    public void openMediaApp() {
        if (activeController == null) return;
        try {
            PendingIntent pi = activeController.getSessionActivity();
            if (pi != null) {
                pi.send();
                return;
            }
            String pkg = activeController.getPackageName();
            if (!TextUtils.isEmpty(pkg)) {
                Intent launch = context.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(launch);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void unbindActiveController() {
        progressHandler.removeCallbacks(progressTicker);
        if (activeController != null) {
            try {
                activeController.unregisterCallback(controllerCallback);
            } catch (Throwable ignored) {
            }
            activeController = null;
        }
    }

    public void destroy() {
        unbindActiveController();
        if (sessionManager != null && registered) {
            try {
                sessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener);
            } catch (Throwable ignored) {
            }
            registered = false;
        }
    }

    private static String safeString(String s) {
        return s != null ? s.trim() : "";
    }

    private static Bitmap scaleBitmap(Bitmap src, int maxPx) {
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= maxPx && h <= maxPx) {
            return src;
        }
        float scale = Math.min((float) maxPx / w, (float) maxPx / h);
        return Bitmap.createScaledBitmap(
                src,
                Math.max(1, Math.round(w * scale)),
                Math.max(1, Math.round(h * scale)),
                true
        );
    }
}
