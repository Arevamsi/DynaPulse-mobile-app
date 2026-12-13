package com.dynapulse.island.timer;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Drift-free multi-timer & stopwatch engine shared across MainActivity and DynamicIslandService.
 * Runs ticker callbacks only while actively counting (zero polling when paused/idle).
 */
public final class TimerStopwatchManager {

    public static final class TimerItem {
        public final int id;
        public final String label;
        public boolean running;
        public boolean paused;
        public long remainingMs;
        public long endRealtimeMs;

        public TimerItem(int id, String label, long durationMs, long nowRealtime) {
            this.id = id;
            this.label = label;
            this.running = true;
            this.paused = false;
            this.remainingMs = durationMs;
            this.endRealtimeMs = nowRealtime + durationMs;
        }
    }

    public interface Listener {
        void onTimerTick(boolean running, boolean paused, long remainingMs);
        void onTimerFinished();
        void onStopwatchTick(boolean running, boolean paused, long elapsedMs);
    }

    private static volatile TimerStopwatchManager instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final List<TimerItem> timers = new ArrayList<>();
    private int nextTimerId = 1;
    private int focusedTimerIndex = 0;

    // Stopwatch state
    private boolean stopwatchRunning = false;
    private boolean stopwatchPaused = false;
    private long stopwatchAccumulatedMs = 0L;
    private long stopwatchStartRealtimeMs = 0L;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            boolean anyRunning = false;
            long now = SystemClock.elapsedRealtime();

            List<TimerItem> finishedList = new ArrayList<>();
            for (TimerItem item : timers) {
                if (item.running) {
                    long rem = Math.max(0L, item.endRealtimeMs - now);
                    item.remainingMs = rem;
                    if (rem <= 0L) {
                        item.running = false;
                        item.paused = false;
                        finishedList.add(item);
                    } else {
                        anyRunning = true;
                    }
                }
            }

            if (!finishedList.isEmpty()) {
                timers.removeAll(finishedList);
                if (focusedTimerIndex >= timers.size()) {
                    focusedTimerIndex = Math.max(0, timers.size() - 1);
                }
                notifyTimerTick();
                notifyTimerFinished();
            } else if (!timers.isEmpty()) {
                notifyTimerTick();
            }

            if (stopwatchRunning) {
                long elapsed = stopwatchAccumulatedMs + (now - stopwatchStartRealtimeMs);
                notifyStopwatchTick(elapsed);
                anyRunning = true;
            }

            if (anyRunning) {
                handler.postDelayed(this, 250L);
            }
        }
    };

    private TimerStopwatchManager() {}

    public static TimerStopwatchManager getInstance() {
        if (instance == null) {
            synchronized (TimerStopwatchManager.class) {
                if (instance == null) {
                    instance = new TimerStopwatchManager();
                }
            }
        }
        return instance;
    }

    public void addListener(Listener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
            listener.onTimerTick(isTimerRunning(), isTimerPaused(), getTimerRemainingMs());
            listener.onStopwatchTick(stopwatchRunning, stopwatchPaused, getStopwatchElapsedMs());
        }
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public void startTimer(long durationMs) {
        addTimer(durationMs, "Timer");
    }

    public void addTimer(long durationMs, String label) {
        if (durationMs <= 0L) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (timers.size() >= 4) {
            timers.remove(0);
        }
        TimerItem item = new TimerItem(nextTimerId++, label, durationMs, now);
        timers.add(item);
        focusedTimerIndex = timers.size() - 1;
        notifyTimerTick();
        scheduleTicker();
    }

    public int getActiveTimerCount() {
        return timers.size();
    }

    public String getFocusedTimerLabel() {
        TimerItem item = getFocusedTimer();
        if (item == null) return "Timer";
        return timers.size() > 1
                ? item.label + " (" + (focusedTimerIndex + 1) + "/" + timers.size() + ")"
                : item.label;
    }

    public void cycleTimer() {
        if (timers.size() <= 1) return;
        focusedTimerIndex = (focusedTimerIndex + 1) % timers.size();
        notifyTimerTick();
    }

    public void toggleTimerPause() {
        TimerItem item = getFocusedTimer();
        if (item == null) return;
        if (item.running) {
            item.remainingMs = Math.max(0L, item.endRealtimeMs - SystemClock.elapsedRealtime());
            item.running = false;
            item.paused = true;
            notifyTimerTick();
        } else if (item.paused && item.remainingMs > 0L) {
            item.endRealtimeMs = SystemClock.elapsedRealtime() + item.remainingMs;
            item.running = true;
            item.paused = false;
            notifyTimerTick();
            scheduleTicker();
        }
    }

    public void resetTimer() {
        TimerItem item = getFocusedTimer();
        if (item != null) {
            timers.remove(item);
        }
        if (focusedTimerIndex >= timers.size()) {
            focusedTimerIndex = Math.max(0, timers.size() - 1);
        }
        notifyTimerTick();
        stopTickerIfIdle();
    }

    public void resetAllTimers() {
        timers.clear();
        focusedTimerIndex = 0;
        notifyTimerTick();
        stopTickerIfIdle();
    }

    public void startStopwatch() {
        if (stopwatchRunning) {
            return;
        }
        stopwatchStartRealtimeMs = SystemClock.elapsedRealtime();
        stopwatchRunning = true;
        stopwatchPaused = false;
        notifyStopwatchTick(getStopwatchElapsedMs());
        scheduleTicker();
    }

    public void toggleStopwatchPause() {
        if (stopwatchRunning) {
            stopwatchAccumulatedMs += (SystemClock.elapsedRealtime() - stopwatchStartRealtimeMs);
            stopwatchRunning = false;
            stopwatchPaused = true;
            notifyStopwatchTick(stopwatchAccumulatedMs);
        } else if (stopwatchPaused) {
            stopwatchStartRealtimeMs = SystemClock.elapsedRealtime();
            stopwatchRunning = true;
            stopwatchPaused = false;
            notifyStopwatchTick(stopwatchAccumulatedMs);
            scheduleTicker();
        } else {
            startStopwatch();
        }
    }

    public void resetStopwatch() {
        stopwatchRunning = false;
        stopwatchPaused = false;
        stopwatchAccumulatedMs = 0L;
        stopwatchStartRealtimeMs = 0L;
        notifyStopwatchTick(0L);
        stopTickerIfIdle();
    }

    private TimerItem getFocusedTimer() {
        if (timers.isEmpty()) return null;
        if (focusedTimerIndex < 0 || focusedTimerIndex >= timers.size()) {
            focusedTimerIndex = 0;
        }
        return timers.get(focusedTimerIndex);
    }

    public boolean isTimerRunning() {
        TimerItem item = getFocusedTimer();
        return item != null && item.running;
    }

    public boolean isTimerPaused() {
        TimerItem item = getFocusedTimer();
        return item != null && item.paused;
    }

    public long getTimerRemainingMs() {
        TimerItem item = getFocusedTimer();
        if (item == null) return 0L;
        if (item.running) {
            return Math.max(0L, item.endRealtimeMs - SystemClock.elapsedRealtime());
        }
        return item.remainingMs;
    }

    public boolean isStopwatchRunning() {
        return stopwatchRunning;
    }

    public boolean isStopwatchPaused() {
        return stopwatchPaused;
    }

    public long getStopwatchElapsedMs() {
        if (stopwatchRunning) {
            return stopwatchAccumulatedMs + (SystemClock.elapsedRealtime() - stopwatchStartRealtimeMs);
        }
        return stopwatchAccumulatedMs;
    }

    private void scheduleTicker() {
        handler.removeCallbacks(tickRunnable);
        handler.post(tickRunnable);
    }

    private void stopTickerIfIdle() {
        boolean anyTimerRunning = false;
        for (TimerItem item : timers) {
            if (item.running) {
                anyTimerRunning = true;
                break;
            }
        }
        if (!anyTimerRunning && !stopwatchRunning) {
            handler.removeCallbacks(tickRunnable);
        }
    }

    private void notifyTimerTick() {
        boolean running = isTimerRunning();
        boolean paused = isTimerPaused();
        long rem = getTimerRemainingMs();
        for (Listener l : listeners) {
            l.onTimerTick(running, paused, rem);
        }
    }

    private void notifyTimerFinished() {
        for (Listener l : listeners) {
            l.onTimerFinished();
        }
    }

    private void notifyStopwatchTick(long elapsedMs) {
        for (Listener l : listeners) {
            l.onStopwatchTick(stopwatchRunning, stopwatchPaused, elapsedMs);
        }
    }

    public static String formatDuration(long ms) {
        long totalSeconds = Math.max(0L, (ms + 500L) / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }
}
